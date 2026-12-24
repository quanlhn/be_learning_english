package com.learningenglish.telegram;

import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import com.learningenglish.account.*;
import com.learningenglish.learning.*;
import com.learningenglish.review.*;
import com.learningenglish.testing.ReviewMatchSupport;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.*;
import org.springframework.test.util.AopTestUtils;
import org.springframework.transaction.support.TransactionTemplate;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={"app.matches.scheduling-enabled=false","app.telegram.enabled=true","app.telegram.worker-enabled=false",
        "app.telegram.bot-token=123:abcdefghijklmnopqrstuvwxyz","app.telegram.bot-username=learn_test_bot","app.telegram.webhook-secret=aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"})
class TelegramFlowIT extends ReviewMatchSupport {
    @Autowired TelegramService service;
    @Autowired TelegramUpdateService updates;
    @Autowired TelegramQueue queue;
    @Autowired TelegramLinkRepository links;
    @Autowired TelegramLinkTokenRepository tokens;
    @Autowired TelegramDeliveryRepository deliveries;
    @Autowired TelegramOutgoingRepository outgoing;
    @Autowired ReviewItemRepository items;
    @Autowired TransactionTemplate transaction;
    @Autowired LearningService learning;
    @MockitoBean TelegramGateway gateway;
    @MockitoSpyBean QuestionBank bank;
    @MockitoSpyBean ReviewInboxService inbox;
    TelegramWorker worker;
    static final AtomicLong IDS=new AtomicLong(100000);
    static final AtomicLong TEST_DAY=new AtomicLong();
    @BeforeEach void setupTelegram() {
        now.set(now.get().plusSeconds(TEST_DAY.incrementAndGet()*10*86400));
        when(gateway.send(anyString(),anyLong(),anyString())).thenAnswer(call->IDS.incrementAndGet());
        worker=new TelegramWorker(service,queue,gateway);
    }
    long update() { return IDS.incrementAndGet(); }
    TelegramDtos.Update message(long user,String text,Long reply) {
        return new TelegramDtos.Update(update(),new TelegramDtos.Message(update(),new TelegramDtos.Sender(user,false,"learner"),
                new TelegramDtos.Chat(user,"private"),text,reply==null?null:new TelegramDtos.Reply(reply)),null);
    }
    void connect(UUID account,long user) {
        var challenge=service.challenge(account);String token=challenge.deepLink().split("start=")[1];
        updates.process(message(user,"/start "+token,null));worker.flush();assertThat(service.settings(account).linked()).isTrue();
    }
    TelegramDtos.ScheduleRequest config(TelegramDtos.Purpose purpose,int count,StudyArea area) {
        return TelegramTimesTest.once(EnumSet.allOf(DayOfWeek.class),LocalTime.of(0,1),"UTC",area,EnglishLevel.B2,purpose,count,true);
    }
    QuestionVersion choice() { return fixtures.question(StudyArea.GRAMMAR,EnglishLevel.B2,LearningFixtures.choice(),"telegram-"+UUID.randomUUID()); }
    void selectNew(List<QuestionVersion> versions) {
        doReturn(versions.stream().map(q->bank.get(q.getId())).toList()).when(bank).newQuestions(eq(owner),any(),any(),anyInt(),anySet());
        doReturn(List.of()).when(bank).furtherQuestions(any(),any(),anyInt(),anySet(),anyList());doReturn(true).when(bank).telegramReady(any(),any());
    }
    TelegramDelivery run(TelegramDtos.Purpose purpose,int count) {
        service.saveSchedule(owner,config(purpose,count,StudyArea.GRAMMAR));
        now.set(service.settings(owner).schedule().nextRunAt());service.prepare(owner);worker.flush();
        return deliveries.findByAccountIdOrderByCreatedAtDescIdDesc(owner,org.springframework.data.domain.PageRequest.of(0,1)).getContent().get(0);
    }
    TelegramDtos.AssignedSet assigned(TelegramDelivery d) { return service.assigned(deliveries.findById(d.getId()).orElseThrow()); }
    List<TelegramOutgoing> sent(long chat) { return outgoing.findByChatIdAndStatusOrderByAvailableAtAscIdAsc(chat,"SENT"); }
    List<String> sentTexts(long chat) { return sent(chat).stream().filter(o->o.getMethod().equals("sendMessage")).map(o->TelegramMessage.body(o.getContent()).get("text").toString()).toList(); }
    long questionMessage(TelegramDelivery d) {
        return outgoing.findByDeliveryId(d.getId()).stream().filter(o->o.getMethod().equals("sendMessage")&&o.getMessageId()!=null).findFirst().orElseThrow().getMessageId();
    }
    @Test void linkCodesAreHashedSingleUseExpiringAndCannotStealLinkedTelegramIdentity() {
        long user=update();var challenge=service.challenge(owner);String token=challenge.deepLink().split("start=")[1];
        assertThat(tokens.findById(token)).isEmpty();
        var request=message(user,"/start "+token,null);updates.process(request);updates.process(request);
        assertThat(service.settings(owner).linked()).isTrue();
        UUID other=account();var otherToken=service.challenge(other).deepLink().split("start=")[1];
        updates.process(message(user,"/start "+otherToken,null));assertThat(service.settings(other).linked()).isFalse();
        service.disconnect(owner);updates.process(message(user,"/start "+token,null));assertThat(service.settings(owner).linked()).isFalse();
        var expired=service.challenge(owner).deepLink().split("start=")[1];now.set(now.get().plusSeconds(600));
        updates.process(message(user,"/start "+expired,null));assertThat(service.settings(owner).linked()).isFalse();
    }
    @Test void replacementTokenRevokesOldOneAndOnlyPrivateHumanStartIsAccepted() {
        String old=service.challenge(owner).deepLink().split("start=")[1];String fresh=service.challenge(owner).deepLink().split("start=")[1];
        updates.process(message(update(),"/start "+old,null));assertThat(service.settings(owner).linked()).isFalse();
        long user=update();updates.process(new TelegramDtos.Update(update(),new TelegramDtos.Message(update(),new TelegramDtos.Sender(user,false,null),new TelegramDtos.Chat(-1L,"group"),"/start "+fresh,null),null));
        assertThat(service.settings(owner).linked()).isFalse();updates.process(message(user,"/start "+fresh,null));assertThat(service.settings(owner).linked()).isTrue();
    }
    @Test void webhookSecretIsExactAndBrowserRoutesKeepSessionCsrfAndOwnership() throws Exception {
        String body=mapper.writeValueAsString(message(update(),"/start",null));
        mvc.perform(post("/api/telegram/webhook").contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("TELEGRAM_WEBHOOK_FORBIDDEN"));
        mvc.perform(post("/api/telegram/webhook").header("X-Telegram-Bot-Api-Secret-Token","a".repeat(32)).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk());
        mvc.perform(get("/api/telegram/settings")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/telegram/link-token")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/telegram/link-token").with(learner(owner)).with(csrf())).andExpect(status().isCreated());
        mvc.perform(put("/api/telegram/schedule").with(learner(owner)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(config(TelegramDtos.Purpose.REVIEW,2,StudyArea.GRAMMAR))))
                .andExpect(status().isConflict());
        connect(owner,update());var d=run(TelegramDtos.Purpose.REVIEW,1);
        mvc.perform(get("/api/telegram/deliveries/{id}",d.getId()).with(learner(account()))).andExpect(status().isNotFound());
        mvc.perform(put("/api/telegram/schedule").with(learner(owner)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(config(TelegramDtos.Purpose.REVIEW,11,StudyArea.GRAMMAR))))
                .andExpect(status().isBadRequest());
    }
    @Test void scheduleAcceptsOneTimeFromOldClientsAndSeveralWithOptionsFromNewOnes() throws Exception {
        connect(owner,update());String base="\"daysOfWeek\":[\"MONDAY\"],\"timezone\":\"UTC\",\"area\":\"GRAMMAR\",\"level\":\"B2\",\"purpose\":\"REVIEW\",\"questionCount\":2,\"enabled\":true";
        java.util.function.Function<String,org.springframework.test.web.servlet.ResultActions> save=extra->{
            try { return mvc.perform(put("/api/telegram/schedule").with(learner(owner)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{"+base+extra+"}")); } catch(Exception failure) { throw new IllegalStateException(failure); }
        };
        save.apply(",\"times\":[\"20:30\",\"07:00:00\"],\"reminderMinutes\":120,\"quietFrom\":\"22:00\",\"quietTo\":\"06:30\"").andExpect(status().isOk()).andExpect(jsonPath("$.schedule.time").value("07:00:00"))
                .andExpect(jsonPath("$.schedule.times[1]").value("20:30:00")).andExpect(jsonPath("$.schedule.reminderMinutes").value(120)).andExpect(jsonPath("$.schedule.quietFrom").value("22:00:00")).andExpect(jsonPath("$.schedule.quietTo").value("06:30:00"));
        save.apply(",\"time\":\"20:30:00\"").andExpect(status().isOk()).andExpect(jsonPath("$.schedule.times.length()").value(1)).andExpect(jsonPath("$.schedule.reminderMinutes").doesNotExist());
        // A page from before this version edits "time" and returns the list it loaded.
        save.apply(",\"time\":\"19:00:00\",\"times\":[\"20:30:00\"]").andExpect(status().isOk()).andExpect(jsonPath("$.schedule.time").value("19:00:00")).andExpect(jsonPath("$.schedule.times.length()").value(1));
        save.apply(",\"time\":\"07:00:00\",\"times\":[\"07:00:00\",\"20:30:00\"]").andExpect(status().isOk()).andExpect(jsonPath("$.schedule.times.length()").value(2));
        for(String bad:List.of("",",\"times\":[]",",\"times\":[null]",",\"times\":[\"01:00\",\"02:00\",\"03:00\",\"04:00\",\"05:00\",\"06:00\",\"07:00\"]",",\"time\":\"20:30\",\"reminderMinutes\":29",
                ",\"time\":\"23:00\",\"quietFrom\":\"22:00\",\"quietTo\":\"06:30\"",",\"time\":\"20:30\",\"quietFrom\":\"22:00\"")) { save.apply(bad).andExpect(status().isBadRequest()); }
    }
    @Test void ac0501SingleNewQuestionRespectsSchedulePauseAndUnlinkStopsNewRuns() {
        connect(owner,update());selectNew(List.of(choice()));
        service.saveSchedule(owner,config(TelegramDtos.Purpose.NEW_LEARNING,1,StudyArea.GRAMMAR));
        service.prepare(owner);assertThat(service.history(owner,0,20).items()).isEmpty();
        now.set(service.settings(owner).schedule().nextRunAt());service.prepare(owner);
        service.pause(owner);worker.flush();
        assertThat(service.history(owner,0,20).items().get(0).status()).isEqualTo("CANCELLED");
        now.set(now.get().plusSeconds(86400));service.prepare(owner);assertThat(service.history(owner,0,20).totalElements()).isEqualTo(1);
        var delivered=run(TelegramDtos.Purpose.NEW_LEARNING,1);assertThat(deliveries.findById(delivered.getId()).orElseThrow().getStatus()).isEqualTo("SENT");
        service.disconnect(owner);assertThat(service.settings(owner).schedule().enabled()).isFalse();
        assertThat(service.delivery(owner,delivered.getId()).id()).isEqualTo(delivered.getId());
    }
    @Test void ac0502LateReplyUsesOldPinnedVersionAndRedeliveredWebhookGradesOnce() {
        long user=update();connect(owner,user);var first=choice();selectNew(List.of(first));var old=run(TelegramDtos.Purpose.NEW_LEARNING,1);
        selectNew(List.of(fixtures.question(StudyArea.GRAMMAR,EnglishLevel.B2,LearningFixtures.text(),"newer-"+UUID.randomUUID())));
        var recent=run(TelegramDtos.Purpose.NEW_LEARNING,1);
        var response=message(user,"B",questionMessage(old));updates.process(response);updates.process(response);
        assertThat(service.delivery(owner,old.getId()).result().answers().get(0).questionVersionId()).isEqualTo(first.getId());
        assertThat(service.delivery(owner,recent.getId()).result()).isNull();
        var item=items.findByAccountIdAndKnowledgeKey(owner,first.getKnowledgeKey()).orElseThrow();assertThat(item.getWrongCount()).isEqualTo(1);
        assertThat(inbox.history(owner,item.getId(),0,20).totalElements()).isEqualTo(1);
        updates.process(message(user,"A",questionMessage(old)));assertThat(service.delivery(owner,old.getId()).result().correctAnswers()).isZero();
        assertThat(items.findById(item.getId()).orElseThrow().getWrongCount()).isEqualTo(1);
    }
    @Test void ac0503RepeatedNumberIsRejectedIncompleteAnswersWaitAndOnlyWrongQuestionsEnterReview() {
        long user=update();connect(owner,user);var qs=List.of(choice(),choice(),choice());selectNew(qs);var d=run(TelegramDtos.Purpose.NEW_LEARNING,3);
        updates.process(message(user,"1=A\n1=B\n3=A",questionMessage(d)));assertThat(assigned(d).answers()).isEmpty();
        updates.process(message(user,"1=A\n2=B",questionMessage(d)));assertThat(service.delivery(owner,d.getId()).result()).isNull();
        assertThat(assigned(d).open()).containsExactly(3);assertThat(inbox.summary(owner).totalItems()).isZero();
        updates.process(message(user,"1=A\n2=B\n3=A",questionMessage(d)));
        assertThat(service.delivery(owner,d.getId()).result().correctAnswers()).isEqualTo(2);assertThat(inbox.summary(owner).totalItems()).isEqualTo(1);
    }
    @Test void wrongWebAndTelegramAggregateThenCorrectTelegramReviewMovesSharedDueDate() {
        long user=update();connect(owner,user);var q=choice();var lesson=fixtures.lesson(StudyArea.GRAMMAR,EnglishLevel.B2,"tg-"+UUID.randomUUID(),List.of(q));
        var attempt=learning.start(owner,lesson.getId(),UUID.randomUUID());
        learning.submit(owner,attempt.id(),1,new LearningDtos.SubmitRequest(UUID.randomUUID(),new LearningDtos.Answer("b",null,null,null,null,null)));
        selectNew(List.of(q));var d=run(TelegramDtos.Purpose.NEW_LEARNING,1);updates.process(message(user,"B",questionMessage(d)));
        var item=items.findByAccountIdAndKnowledgeKey(owner,q.getKnowledgeKey()).orElseThrow();assertThat(item.getWrongCount()).isEqualTo(2);
        assertThat(inbox.history(owner,item.getId(),0,20).items()).extracting(ReviewInboxService.History::source).containsExactly(ReviewSource.WEB_LESSON,ReviewSource.TELEGRAM);
        var reviewDelivery=run(TelegramDtos.Purpose.REVIEW,1);updates.process(message(user,"A",questionMessage(reviewDelivery)));
        assertThat(inbox.summary(owner).dueItems()).isZero();
        service.saveSchedule(owner,TelegramTimesTest.once(EnumSet.allOf(DayOfWeek.class),LocalTime.of(0,2),"UTC",StudyArea.GRAMMAR,EnglishLevel.B2,TelegramDtos.Purpose.REVIEW,1,true));
        now.set(service.settings(owner).schedule().nextRunAt());service.prepare(owner);worker.flush();
        assertThat(service.history(owner,0,20).items().get(0).reason()).isEqualTo("NO_MATCHING_DUE_ITEMS");
    }
    @Test void shortContentStillSendsWhatIsAvailable() {
        long user=update();connect(owner,user);selectNew(List.of(choice()));var d=run(TelegramDtos.Purpose.NEW_LEARNING,3);
        assertThat(service.delivery(owner,d.getId()).status()).isEqualTo("SENT");
        assertThat(sentTexts(user)).last().asString().contains("Chỉ còn 1 câu mới phù hợp");
        updates.process(message(user,"A",null));assertThat(service.delivery(owner,d.getId()).status()).isEqualTo("GRADED");
    }
    @Test void emptyContentSkipsAndTellsTheLearnerOnceUntilTheReasonOrScheduleChanges() {
        long user=update();connect(owner,user);selectNew(List.of());int before=sentTexts(user).size();
        var d=run(TelegramDtos.Purpose.NEW_LEARNING,3);
        assertThat(service.delivery(owner,d.getId()).reason()).isEqualTo("INSUFFICIENT_NEW_CONTENT");assertThat(outgoing.findByDeliveryId(d.getId())).isEmpty();
        assertThat(service.settings(owner).schedule().nextRunAt()).isAfter(now.get());
        assertThat(sentTexts(user)).hasSize(before+1).last().asString().contains("hết câu mới","Ngữ pháp B2");
        run(TelegramDtos.Purpose.NEW_LEARNING,3);assertThat(sentTexts(user)).hasSize(before+1);
        run(TelegramDtos.Purpose.REVIEW,3);assertThat(sentTexts(user)).hasSize(before+2).last().asString().contains("chưa có mục ôn");
        selectNew(List.of(choice()));run(TelegramDtos.Purpose.NEW_LEARNING,1);selectNew(List.of());run(TelegramDtos.Purpose.NEW_LEARNING,1);
        assertThat(sentTexts(user)).hasSize(before+4);
    }
    @Test void simultaneousWebhookCopiesAndSimultaneousScheduleTicksDoNotDuplicateEffects() throws Exception {
        long user=update();connect(owner,user);var q=choice();selectNew(List.of(q));service.saveSchedule(owner,config(TelegramDtos.Purpose.NEW_LEARNING,1,StudyArea.GRAMMAR));
        now.set(service.settings(owner).schedule().nextRunAt());parallel(()->{service.prepare(owner);return true;},()->{service.prepare(owner);return true;});worker.flush();
        assertThat(service.history(owner,0,20).totalElements()).isEqualTo(1);var d=deliveries.findById(service.history(owner,0,20).items().get(0).id()).orElseThrow();
        var response=message(user,"B",questionMessage(d));parallel(()->{updates.process(response);return true;},()->{updates.process(response);return true;});
        assertThat(items.findByAccountIdAndKnowledgeKey(owner,q.getKnowledgeKey()).orElseThrow().getWrongCount()).isEqualTo(1);
    }
    @Test void gradeFailureRollsBackHistoryAndUpdateReceiptThenWebhookCanRetry() {
        long user=update();connect(owner,user);var q=choice();selectNew(List.of(q));var d=run(TelegramDtos.Purpose.NEW_LEARNING,1);
        var response=message(user,"B",questionMessage(d));ReviewInboxService target=AopTestUtils.getUltimateTargetObject(inbox);
        doAnswer(call->{call.callRealMethod();throw new IllegalStateException("simulated failure after history write");})
                .when(target).recordTelegramResult(eq(owner),any(),any(),anyBoolean());
        assertThatThrownBy(()->updates.process(response)).isInstanceOf(IllegalStateException.class);
        assertThat(service.delivery(owner,d.getId()).result()).isNull();assertThat(inbox.summary(owner).totalItems()).isZero();
        doCallRealMethod().when(target).recordTelegramResult(eq(owner),any(),any(),anyBoolean());
        updates.process(response);assertThat(service.delivery(owner,d.getId()).status()).isEqualTo("GRADED");
    }
    @Test void explicitRateLimitRetriesButAmbiguousSendIsNotAutomaticallyRepeated() {
        connect(owner,update());selectNew(List.of(choice()));service.saveSchedule(owner,config(TelegramDtos.Purpose.NEW_LEARNING,1,StudyArea.GRAMMAR));
        now.set(service.settings(owner).schedule().nextRunAt());service.prepare(owner);
        var command=queue.claim().orElseThrow();queue.acknowledge(command.id(),null,new TelegramGateway.SendFailure("RATE_LIMITED",12,false));
        assertThat(queue.claim()).isEmpty();now.set(now.get().plusSeconds(12));var retry=queue.claim().orElseThrow();assertThat(retry.id()).isEqualTo(command.id());
        queue.acknowledge(retry.id(),null,new TelegramGateway.SendFailure("TRANSPORT_UNKNOWN",null,true));
        assertThat(queue.claim()).isEmpty();assertThat(service.history(owner,0,20).items().get(0).status()).isEqualTo("UNCERTAIN");
    }
    @Test void crashAfterClaimIsMarkedUncertainAndOldBindingCannotAnswerAfterRelink() {
        long user=update();connect(owner,user);selectNew(List.of(choice()));var d=run(TelegramDtos.Purpose.NEW_LEARNING,1);
        long oldMessage=questionMessage(d);service.disconnect(owner);UUID other=account();connect(other,user);
        updates.process(message(user,"A",oldMessage));assertThat(service.delivery(owner,d.getId()).result()).isNull();
        service.disconnect(other);connect(owner,user);selectNew(List.of(choice()));service.saveSchedule(owner,config(TelegramDtos.Purpose.NEW_LEARNING,1,StudyArea.GRAMMAR));
        now.set(service.settings(owner).schedule().nextRunAt());service.prepare(owner);queue.claim().orElseThrow();
        now.set(now.get().plusSeconds(61));assertThat(queue.claim()).isEmpty();assertThat(service.history(owner,0,20).items().get(0).status()).isEqualTo("UNCERTAIN");
    }
    @Test void listeningPublicMp3QueuesAudioAndPlainMessageAnswersTheOpenLesson() {
        long user=update();connect(owner,user);var definition=LearningFixtures.listening();var p=definition.prompt();
        var audio=new QuestionDefinition(definition.type(),new QuestionDefinition.Prompt(p.instruction(),p.text(),p.context(),p.options(),p.tiles(),p.sentences(),p.errorSegments(),"https://media.example.com/test.mp3"),definition.rules(),definition.explanation(),definition.example(),definition.transcript());
        var q=fixtures.question(StudyArea.LISTENING,EnglishLevel.B2,audio,"listen-"+UUID.randomUUID());selectNew(List.of(q));
        service.saveSchedule(owner,config(TelegramDtos.Purpose.NEW_LEARNING,1,StudyArea.LISTENING));now.set(service.settings(owner).schedule().nextRunAt());service.prepare(owner);worker.flush();
        var d=service.history(owner,0,20).items().get(0);verify(gateway).send(eq("sendAudio"),eq(user),eq("https://media.example.com/test.mp3"));
        updates.process(message(user,"A",null));assertThat(service.delivery(owner,d.id()).result().correctAnswers()).isEqualTo(1);
    }
    @Test void reviewPreparationUsesVariantAndUnavailableReviewedContentSkipsWithoutAHotRetryLoop() {
        long user=update();connect(owner,user);var q=choice();
        transaction.executeWithoutResult(tx->inbox.recordMistake(owner,new MistakeSource(q.getKnowledgeKey(),q.getKnowledgeTitle(),q.getArea(),q.getLevel(),null,q.getId(),UUID.randomUUID(),now.get(),ReviewSource.TELEGRAM,null,null)));
        var alternative=fixtures.question(StudyArea.GRAMMAR,EnglishLevel.B2,LearningFixtures.text(),q.getKnowledgeKey());
        var sent=run(TelegramDtos.Purpose.REVIEW,1);
        var snapshot=mapper.convertValue(readJson(sent.getQuestionsJson()),TelegramDtos.AssignedSet.class);
        assertThat(snapshot.questions().get(0).versionId()).isEqualTo(alternative.getId());
        updates.process(message(user,"make",questionMessage(sent)));assertThat(inbox.summary(owner).dueItems()).isZero();
        now.set(now.get().plusSeconds(86400));
        doReturn(Optional.empty()).when(bank).availableVariant(eq(q.getKnowledgeKey()),any(),any(),any());
        var skipped=run(TelegramDtos.Purpose.REVIEW,1);
        assertThat(service.delivery(owner,skipped.getId()).reason()).isEqualTo("CONTENT_UNAVAILABLE");
        Instant next=service.settings(owner).schedule().nextRunAt();service.prepare(owner);assertThat(service.settings(owner).schedule().nextRunAt()).isEqualTo(next);
    }
    private com.fasterxml.jackson.databind.JsonNode readJson(String value) {
        try { return mapper.readTree(value); } catch(Exception impossible) { throw new AssertionError(impossible); }
    }
    @Test void permanentProviderFailureStopsDeliveryInsteadOfLeavingItPreparedForever() {
        connect(owner,update());selectNew(List.of(choice()));service.saveSchedule(owner,config(TelegramDtos.Purpose.NEW_LEARNING,1,StudyArea.GRAMMAR));
        now.set(service.settings(owner).schedule().nextRunAt());service.prepare(owner);
        var command=queue.claim().orElseThrow();queue.acknowledge(command.id(),null,new TelegramGateway.SendFailure("BOT_BLOCKED",null,false));
        assertThat(service.history(owner,0,20).items().get(0).status()).isEqualTo("FAILED");assertThat(queue.claim()).isEmpty();
    }
}
