package com.learningenglish.telegram;

import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import com.learningenglish.account.*;
import com.learningenglish.learning.*;
import com.learningenglish.learning.QuestionDefinition.*;
import com.learningenglish.review.*;
import com.learningenglish.testing.ReviewMatchSupport;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.*;
import org.springframework.transaction.support.TransactionTemplate;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** A linked learner, a mocked Bot API and short ways to chat with the bot; services and H2 are real. */
@SpringBootTest(properties={"app.matches.scheduling-enabled=false","app.telegram.enabled=true","app.telegram.worker-enabled=false",
        "app.telegram.bot-token=123:abcdefghijklmnopqrstuvwxyz","app.telegram.bot-username=learn_test_bot","app.telegram.webhook-secret=aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"})
abstract class TelegramBotSupport extends ReviewMatchSupport {
    static final AtomicLong IDS=new AtomicLong(5_000_000),TEST_DAY=new AtomicLong();
    @Autowired TelegramService service;
    @Autowired TelegramUpdateService updates;
    @Autowired TelegramQueue queue;
    @Autowired TelegramDeliveryRepository deliveries;
    @Autowired TelegramOutgoingRepository outgoing;
    @Autowired TelegramLinkRepository links;
    @Autowired ReviewItemRepository items;
    @Autowired TransactionTemplate transaction;
    @MockitoBean TelegramGateway gateway;
    @MockitoSpyBean QuestionBank bank;
    @MockitoSpyBean ReviewInboxService inbox;
    TelegramWorker worker;long user;
    @BeforeEach void setupTelegram() {
        now.set(Instant.parse("2031-01-01T03:00:00Z").plusSeconds(TEST_DAY.incrementAndGet()*40*86400));
        when(gateway.send(anyString(),anyLong(),anyString())).thenAnswer(call->IDS.incrementAndGet());
        worker=new TelegramWorker(service,queue,gateway);user=connect(owner);
    }
    long connect(UUID account) {
        long id=IDS.incrementAndGet();
        updates.process(message(id,"/start "+service.challenge(account).deepLink().split("start=")[1],null));worker.flush();
        assertThat(service.settings(account).linked()).isTrue();return id;
    }
    TelegramDtos.Update message(long from,String text,Long reply) {
        return new TelegramDtos.Update(IDS.incrementAndGet(),new TelegramDtos.Message(IDS.incrementAndGet(),new TelegramDtos.Sender(from,false,"learner"),
                new TelegramDtos.Chat(from,"private"),text,reply==null?null:new TelegramDtos.Reply(reply)),null);
    }
    TelegramDtos.Update tap(long from,String data) { return tap(from,new TelegramDtos.Chat(from,"private"),data); }
    TelegramDtos.Update tap(long from,TelegramDtos.Chat chat,String data) {
        now.set(now.get().plusSeconds(1));
        return new TelegramDtos.Update(IDS.incrementAndGet(),null,new TelegramDtos.CallbackQuery("77",new TelegramDtos.Sender(from,false,"learner"),
                new TelegramDtos.Message(IDS.incrementAndGet(),new TelegramDtos.Sender(1L,true,"bot"),chat,null,null),data));
    }
    /** Sends a chat message and returns what the bot answered. */
    List<String> say(String text) { return say(text,null); }
    List<String> say(String text,Long reply) {
        int before=texts().size();now.set(now.get().plusSeconds(1));updates.process(message(user,text,reply));worker.flush();
        return texts().subList(before,texts().size());
    }
    List<TelegramOutgoing> sent() { return outgoing.findByChatIdAndStatusOrderByAvailableAtAscIdAsc(user,"SENT").stream().filter(row->row.getMethod().equals("sendMessage")).toList(); }
    List<String> texts() { return sent().stream().map(row->TelegramMessage.body(row.getContent()).get("text").toString()).toList(); }
    String choose(TelegramDelivery d,int position,int option) { return "a:"+TelegramFormat.shortId(d.getId())+":"+position+":"+option; }
    TelegramDelivery latest() { return deliveries.findByAccountIdOrderByCreatedAtDescIdDesc(owner,PageRequest.of(0,1)).getContent().get(0); }
    TelegramDelivery fresh(TelegramDelivery d) { return deliveries.findById(d.getId()).orElseThrow(); }
    long messageOf(TelegramDelivery d,int position) {
        return outgoing.findByDeliveryId(d.getId()).stream().filter(row->Integer.valueOf(position).equals(TelegramMessage.position(row.getContent()))).findFirst().orElseThrow().getMessageId();
    }
    QuestionVersion question(QuestionDefinition definition) { return fixtures.question(StudyArea.GRAMMAR,EnglishLevel.B2,definition,"interaction-"+UUID.randomUUID()); }
    void available(QuestionDefinition... definitions) {
        var list=Arrays.stream(definitions).map(this::question).map(q->bank.get(q.getId())).toList();
        doAnswer(call->list.subList(0,Math.min(list.size(),call.getArgument(3)))).when(bank).newQuestions(eq(owner),any(),any(),anyInt(),anySet());
        doReturn(List.of()).when(bank).furtherQuestions(any(),any(),anyInt(),anySet(),anyList());doReturn(true).when(bank).telegramReady(any(),any());
    }
    TelegramDelivery lesson(QuestionDefinition... definitions) {
        available(definitions);now.set(now.get().plusSeconds(11));say("/hoc "+definitions.length);return latest();
    }
    void schedule(TelegramDtos.Purpose purpose,int count,String zone) {
        service.saveSchedule(owner,new TelegramDtos.ScheduleRequest(EnumSet.allOf(DayOfWeek.class),LocalTime.of(20,30),zone,StudyArea.GRAMMAR,EnglishLevel.B2,purpose,count,true));
    }
    QuestionVersion mistake() {
        var q=question(LearningFixtures.choice());
        transaction.executeWithoutResult(tx->inbox.recordMistake(owner,new MistakeSource(q.getKnowledgeKey(),q.getKnowledgeTitle(),q.getArea(),q.getLevel(),null,q.getId(),UUID.randomUUID(),now.get(),ReviewSource.TELEGRAM,null,null)));
        return q;
    }
}
