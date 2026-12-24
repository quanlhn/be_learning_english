package com.learningenglish.telegram;

import java.net.*;
import java.net.http.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import com.fasterxml.jackson.databind.*;
import com.learningenglish.learning.*;
import com.learningenglish.account.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={"app.matches.scheduling-enabled=false","app.telegram.worker-enabled=false",
        "app.telegram.enabled=true","app.telegram.bot-token=123:abcdefghijklmnopqrstuvwxyz","app.telegram.bot-username=learn_test_bot","app.telegram.webhook-secret=aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"})
@ActiveProfiles("test") @DirtiesContext(classMode=DirtiesContext.ClassMode.AFTER_CLASS)
class TelegramHttpIT {
    @LocalServerPort int port;
    @Autowired ObjectMapper mapper;
    @Autowired TelegramService telegram;
    @Autowired TelegramQueue queue;
    @Autowired QuestionVersionRepository questions;
    @Autowired LearningLessonRepository lessons;
    @MockitoBean Clock clock;
    @MockitoBean TelegramGateway gateway;
    @MockitoSpyBean QuestionBank bank;
    String csrf; String accessToken;
    @Test void realBrowserAndSecretWebhookLinkDeliverGradeDeduplicateAndShowSharedReview() throws Exception {
        AtomicReference<Instant> now=new AtomicReference<>(Instant.parse("2030-01-01T00:00:00Z"));
        when(clock.instant()).thenAnswer(call->now.get());when(clock.getZone()).thenReturn(ZoneOffset.UTC);
        when(gateway.send(anyString(),anyLong(),anyString())).thenReturn(8001L,8002L,8003L,8004L);
        var cookies=new CookieManager(null,CookiePolicy.ACCEPT_ALL);
        var browser=HttpClient.newBuilder().cookieHandler(cookies).connectTimeout(Duration.ofSeconds(5)).build();
        {
            csrf=call(browser,"GET","/api/auth/csrf",null,200,false).path("token").asText();
            var registration=call(browser,"POST","/api/auth/register",Map.of("email","tg-http-"+UUID.randomUUID()+"@example.com","password","ExamplePass123!"),201,false);
            accessToken=registration.path("accessToken").asText();
            UUID owner=UUID.fromString(registration.path("account").path("id").asText());
            csrf=call(browser,"GET","/api/auth/csrf",null,200,false).path("token").asText();
            call(browser,"PUT","/api/accounts/me/learning-preferences",Map.of("defaultLevel","B2","areaLevels",Map.of()),200,false);
            String link=call(browser,"POST","/api/telegram/link-token",null,201,false).path("deepLink").asText();
            String token=link.split("start=")[1];
            call(browser,"POST","/api/telegram/webhook",Map.of("update_id",90001,"message",Map.of("message_id",90002,"from",Map.of("id",123456789,"is_bot",false),"chat",Map.of("id",123456789,"type","private"),"text","/start "+token)),200,true);
            assertThat(call(browser,"GET","/api/telegram/settings",null,200,false).path("linked").asBoolean()).isTrue();
            var fixture=new LearningFixtures(questions,lessons,mapper);
            var q=fixture.question(StudyArea.GRAMMAR,EnglishLevel.B2,LearningFixtures.choice(),"http-telegram-"+UUID.randomUUID());
            doReturn(List.of(bank.get(q.getId()))).when(bank).newQuestions(eq(owner),any(),any(),anyInt(),anySet());
            call(browser,"PUT","/api/telegram/schedule",Map.of("daysOfWeek",List.of("TUESDAY"),"time","00:01:00","timezone","UTC","area","GRAMMAR","level","B2","purpose","NEW_LEARNING","questionCount",1,"enabled",true),200,false);
            now.set(Instant.parse("2030-01-01T00:01:00Z"));
            new TelegramWorker(telegram,queue,gateway).flush(); // Connection confirmation is message 8001.
            telegram.prepare(owner);new TelegramWorker(telegram,queue,gateway).flush(); // Question is message 8002.
            var update=Map.of("update_id",90003,"message",Map.of("message_id",90004,"from",Map.of("id",123456789,"is_bot",false),"chat",Map.of("id",123456789,"type","private"),"text","B","reply_to_message",Map.of("message_id",8002)));
            call(browser,"POST","/api/telegram/webhook",update,200,true);call(browser,"POST","/api/telegram/webhook",update,200,true);
            var history=call(browser,"GET","/api/telegram/deliveries",null,200,false);
            assertThat(history.path("totalElements").asInt()).isEqualTo(1);
            assertThat(history.path("items").get(0).path("result").path("correctAnswers").asInt()).isZero();
            assertThat(call(browser,"GET","/api/review/summary",null,200,false).path("dueItems").asInt()).isEqualTo(1);
            call(browser,"DELETE","/api/telegram/link",null,204,false);
            assertThat(call(browser,"GET","/api/telegram/settings",null,200,false).path("linked").asBoolean()).isFalse();
        }
    }
    JsonNode call(HttpClient client,String method,String path,Object body,int status,boolean webhook) throws Exception {
        var b=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+path)).timeout(Duration.ofSeconds(10)).header("Content-Type","application/json");
        if(webhook) { b.header("X-Telegram-Bot-Api-Secret-Token","a".repeat(32)); }
        else if(accessToken!=null) { b.header("Authorization","Bearer "+accessToken); }
        b.method(method,body==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)));
        var response=client.send(b.build(),HttpResponse.BodyHandlers.ofString());assertThat(response.statusCode()).describedAs(method+" "+path).isEqualTo(status);
        return status==204?mapper.nullNode():mapper.readTree(response.body());
    }
}
