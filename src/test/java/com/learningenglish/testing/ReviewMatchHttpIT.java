package com.learningenglish.testing;

import java.net.*;
import java.net.http.*;
import java.time.Instant;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import com.fasterxml.jackson.databind.JsonNode;
import com.learningenglish.account.*;
import com.learningenglish.learning.*;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.util.AopTestUtils;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "app.matches.scheduling-enabled=false")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ReviewMatchHttpIT extends ReviewMatchSupport {
    @LocalServerPort private int port;
    @MockitoSpyBean private QuestionBank bank;
    @Test void twoBrowserSessionsPlayShareRankingKeepPrivateMistakesAndReviewWithoutReschedulingOnReplay() throws Exception {
        var question = fixtures.question(StudyArea.VOCABULARY, EnglishLevel.B2, LearningFixtures.choice(), "http-room-" + UUID.randomUUID());
        QuestionBank target = AopTestUtils.getUltimateTargetObject(bank);
        doReturn(List.of(bank.get(question.getId()))).when(target).matchQuestions(StudyArea.VOCABULARY, EnglishLevel.B2, 1);
        Browser host = register(), guest = register();
        var config = Map.of("area", "VOCABULARY", "level", "B2", "questionCount", 1, "secondsPerQuestion", 5, "maxPlayers", 2);
        var room = call(host, "POST", "/api/matches/rooms", Map.of("requestId", UUID.randomUUID(), "displayName", "Host", "config", config), 200);
        String id = room.get("id").asText();
        call(guest, "POST", "/api/matches/rooms/join", Map.of("code", room.get("code").asText(), "displayName", "Guest"), 200);
        call(host, "PUT", "/api/matches/rooms/" + id + "/ready", Map.of("ready", true), 200);
        call(guest, "PUT", "/api/matches/rooms/" + id + "/ready", Map.of("ready", true), 200);
        var started = call(host, "POST", "/api/matches/rooms/" + id + "/start", Map.of(), 200);
        var shared = call(guest, "GET", "/api/matches/rooms/" + id, null, 200);
        assertThat(shared.get("currentQuestion")).isEqualTo(started.get("currentQuestion"));
        assertThat(shared.get("deadline")).isEqualTo(started.get("deadline"));
        now.set(now.get().plusSeconds(1));
        var receipt = call(host, "POST", "/api/matches/rooms/" + id + "/questions/1/answers",
                Map.of("requestId", UUID.randomUUID(), "answer", Map.of("optionId", "b")), 200);
        assertThat(receipt.has("correct")).isFalse(); assertThat(receipt.has("feedback")).isFalse();
        call(guest, "POST", "/api/matches/rooms/" + id + "/questions/1/answers",
                Map.of("requestId", UUID.randomUUID(), "answer", Map.of("optionId", "a")), 200);
        call(host, "GET", "/api/matches/rooms/" + id + "/leaderboard", null, 409);
        now.set(Instant.parse(started.get("deadline").asText()));
        var a = call(host, "GET", "/api/matches/rooms/" + id + "/leaderboard", null, 200);
        var b = call(guest, "GET", "/api/matches/rooms/" + id + "/leaderboard", null, 200);
        assertThat(a).isEqualTo(b);
        assertThat(call(host, "GET", "/api/matches/rooms/" + id + "/me/mistakes", null, 200).get("mistakes").size()).isEqualTo(1);
        assertThat(call(guest, "GET", "/api/matches/rooms/" + id + "/me/mistakes", null, 200).get("mistakes").size()).isZero();
        var inbox = call(host, "GET", "/api/review/items", null, 200);
        assertThat(inbox.get("totalElements").asInt()).isEqualTo(1);
        var session = call(host, "POST", "/api/review/sessions", Map.of("requestId", UUID.randomUUID()), 200);
        var response = Map.of("requestId", UUID.randomUUID(), "answer", Map.of("optionId", "a"));
        String path = "/api/review/sessions/" + session.get("id").asLong() + "/questions/1/responses";
        var saved = call(host, "POST", path, response, 200);
        assertThat(saved.get("outcome").asText()).isEqualTo("INDEPENDENT_CORRECT");
        assertThat(call(host, "POST", path, response, 200)).isEqualTo(saved);
        assertThat(call(host, "GET", "/api/review/summary", null, 200).get("dueItems").asInt()).isZero();
        String item = inbox.get("items").get(0).get("id").asText();
        assertThat(call(host, "GET", "/api/review/items/" + item + "/history", null, 200).get("totalElements").asInt()).isEqualTo(2);
        call(guest, "GET", "/api/review/items/" + item + "/history", null, 404);
    }
    private Browser register() throws Exception {
        Browser browser = new Browser(HttpClient.newBuilder().cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL))
                .connectTimeout(Duration.ofSeconds(5)).build());
        browser.csrf = call(browser, "GET", "/api/auth/csrf", null, 200);
        var registered=call(browser, "POST", "/api/auth/register", Map.of("email", "http-new-" + UUID.randomUUID() + "@example.com", "password", "test-password-123"), 201);
        browser.token=registered.get("accessToken").asText();
        call(browser, "PUT", "/api/accounts/me/learning-preferences", Map.of("defaultLevel", "B2", "areaLevels", Map.of()), 200);
        return browser;
    }
    private JsonNode call(Browser browser, String method, String path, Object body, int expected) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).timeout(Duration.ofSeconds(10));
        if(browser.token!=null) { builder.header("Authorization","Bearer "+browser.token); }
        if (body != null) {

            builder.header("Content-Type", "application/json").method(method, HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)));
        } else { builder.method(method, HttpRequest.BodyPublishers.noBody()); }
        var response = browser.client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).describedAs(method + " " + path).isEqualTo(expected);
        return mapper.readTree(response.body());
    }
    private static class Browser {
        final HttpClient client; JsonNode csrf; String token;
        Browser(HttpClient client) { this.client = client; }
    }
}
