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

/** Buttons, partial answers, plain messages, commands and statistics through the real services and H2. */
class TelegramInteractionIT extends TelegramBotSupport {
    @Test void buttonGradesOnceAndLaterTapsOnlyRepeatTheScore() {
        var d=lesson(LearningFixtures.choice());
        var row=outgoing.findByDeliveryId(d.getId()).get(0);assertThat(row.getContent()).contains(choose(d,1,0),choose(d,1,1));
        var update=tap(user,choose(d,1,1));
        assertThat(updates.process(update)).isEqualTo(new TelegramDtos.WebhookAck(null,"answerCallbackQuery","77","Đã chấm: đúng 0/1 câu."));
        assertThat(updates.process(update)).isEqualTo(TelegramDtos.WebhookAck.answer("77",null));
        assertThat(updates.process(tap(user,choose(d,1,0))).text()).isEqualTo("Đề này đã chấm: đúng 0/1 câu.");
        assertThat(fresh(d).getStatus()).isEqualTo("GRADED");
        var item=items.findByAccountIdAndKnowledgeKey(owner,service.assigned(d).questions().get(0).knowledgeKey()).orElseThrow();
        assertThat(item.getWrongCount()).isEqualTo(1);assertThat(inbox.history(owner,item.getId(),0,20).totalElements()).isEqualTo(1);
        worker.flush();assertThat(texts()).last().asString().contains("Chưa đúng","Bạn trả lời: B (Second choice)","Đáp án: A (First choice)","Ôn lại được ngay: gõ /on").doesNotContain("T03:",d.getId().toString());
    }
    @Test void twoSimultaneousTapsGradeOnce() throws Exception {
        var d=lesson(LearningFixtures.choice());
        var replies=parallel(()->updates.process(tap(user,choose(d,1,1))),()->updates.process(tap(user,choose(d,1,1))));
        assertThat(replies).extracting(TelegramDtos.WebhookAck::text).containsExactlyInAnyOrder("Đã chấm: đúng 0/1 câu.","Đề này đã chấm: đúng 0/1 câu.");
        assertThat(items.findByAccountIdAndKnowledgeKey(owner,service.assigned(d).questions().get(0).knowledgeKey()).orElseThrow().getWrongCount()).isEqualTo(1);
    }
    @Test void buttonsAreBoundToTheLinkedOwnerPrivateChatAndGeneration() {
        var d=lesson(LearningFixtures.choice());long stranger=connect(account());
        assertThat(updates.process(tap(stranger,choose(d,1,0))).text()).contains("Không tìm thấy đề");
        assertThat(updates.process(tap(IDS.incrementAndGet(),choose(d,1,0))).text()).contains("chưa liên kết");
        assertThat(updates.process(tap(user,new TelegramDtos.Chat(-5L,"group"),choose(d,1,0)))).isEqualTo(TelegramDtos.WebhookAck.RECEIVED);
        assertThat(updates.process(tap(user,new TelegramDtos.Chat(stranger,"private"),choose(d,1,0)))).isEqualTo(TelegramDtos.WebhookAck.RECEIVED);
        for(String data:Arrays.asList(null,"","a:x:1:0",choose(d,1,9),choose(d,2,0),"a:"+TelegramFormat.shortId(UUID.randomUUID())+":1:0")) { assertThat(updates.process(tap(user,data)).text()).isNotBlank(); }
        assertThat(fresh(d).getStatus()).isEqualTo("SENT");
        service.disconnect(owner);updates.process(message(user,"/start "+service.challenge(owner).deepLink().split("start=")[1],null));
        assertThat(updates.process(tap(user,choose(d,1,0))).text()).contains("Không tìm thấy đề");
        assertThat(fresh(d).getStatus()).isEqualTo("SENT");
    }
    @Test void questionsAreAnsweredOneByOneAndCanChangeUntilTheLastOne() {
        var d=lesson(LearningFixtures.choice(),LearningFixtures.text(),LearningFixtures.choice());
        assertThat(outgoing.findByDeliveryId(d.getId())).hasSize(3);
        assertThat(texts().subList(texts().size()-3,texts().size())).satisfiesExactly(a->assertThat(a).contains("Câu 1/3","Học mới"),b->assertThat(b).contains("Câu 2/3"),c->assertThat(c).contains("Câu 3/3"));
        assertThat(updates.process(tap(user,choose(d,1,1))).text()).isEqualTo("Đã ghi câu 1: B. Còn câu 2, 3.");
        assertThat(updates.process(tap(user,choose(d,1,0))).text()).isEqualTo("Đã đổi câu 1: A. Còn câu 2, 3.");
        assertThat(say("make")).singleElement().asString().contains("Chưa ghi nhận","2=B","2, 3");
        assertThat(say("make",messageOf(d,2))).containsExactly("Đã ghi câu 2. Còn câu 3.");
        assertThat(fresh(d).getResultJson()).isNull();assertThat(inbox.summary(owner).totalItems()).isZero();
        assertThat(say("b")).singleElement().asString().contains("Kết quả: đúng 2/3 câu","Câu 3: chưa đúng");
        assertThat(service.delivery(owner,d.getId()).result().correctAnswers()).isEqualTo(2);assertThat(inbox.summary(owner).totalItems()).isEqualTo(1);
    }
    @Test void plainMessageAnswersTheNewestOpenLessonAndOldSyntaxStillWorks() {
        var old=lesson(LearningFixtures.choice(),LearningFixtures.choice());var recent=lesson(LearningFixtures.choice());
        say("A");assertThat(fresh(recent).getStatus()).isEqualTo("GRADED");assertThat(fresh(old).getStatus()).isEqualTo("SENT");
        assertThat(say("1=B\n2=A")).singleElement().asString().contains("đúng 1/2 câu");assertThat(fresh(old).getStatus()).isEqualTo("GRADED");
        assertThat(say("A")).singleElement().asString().contains("Không có câu nào chờ trả lời");
    }
    @Test void repeatedQuestionsMakeAnOlderLessonCurrentAgain() {
        var item=mistake();say("/on");var review=latest();assertThat(review.getPurpose()).isEqualTo(TelegramDtos.Purpose.REVIEW);
        var fresh=lesson(LearningFixtures.choice());
        now.set(now.get().plusSeconds(11));
        assertThat(say("/on")).singleElement().asString().contains("Ôn tập: còn 1 câu chưa trả lời");
        assertThat(deliveries.findByAccountIdOrderByCreatedAtDescIdDesc(owner,PageRequest.of(0,9)).getTotalElements()).isEqualTo(2);
        say("A");assertThat(fresh(review).getStatus()).isEqualTo("GRADED");assertThat(fresh(fresh).getStatus()).isEqualTo("SENT");
        assertThat(items.findByAccountIdAndKnowledgeKey(owner,item.getKnowledgeKey()).orElseThrow().getDueAt()).isAfter(now.get());
        assertThat(say("/de")).singleElement().asString().contains("Học mới: còn 1 câu");
        updates.process(tap(user,choose(fresh,1,0)));worker.flush();assertThat(fresh(fresh).getStatus()).isEqualTo("GRADED");
        assertThat(say("/de")).singleElement().asString().contains("Không còn câu nào");
    }
    @Test void hocWorksWhilePausedAndPauseKeepsRequestedLessons() {
        schedule(TelegramDtos.Purpose.NEW_LEARNING,1,"Asia/Ho_Chi_Minh");
        assertThat(say("/tamdung")).singleElement().asString().contains("Đã tạm dừng");assertThat(service.settings(owner).schedule().enabled()).isFalse();
        available(LearningFixtures.choice());updates.process(message(user,"/hoc",null));service.pause(owner);worker.flush();
        var d=latest();assertThat(d.getStatus()).isEqualTo("SENT");assertThat(service.assigned(d).onDemand()).isTrue();
        assertThat(say("/tamdung")).singleElement().asString().contains("tạm dừng sẵn");
    }
    @Test void hocLimitsRepeatsPerTenSecondsAndQuestionsPerDay() {
        lesson(LearningFixtures.choice());
        assertThat(say("/hoc")).singleElement().asString().contains("Đợi 10 giây");
        var five=new QuestionDefinition[5];Arrays.fill(five,LearningFixtures.choice());available(five);
        for(int i=0;i<20;i++) { now.set(now.get().plusSeconds(61));say("/hoc 5"); }
        now.set(now.get().plusSeconds(61));assertThat(say("/hoc")).singleElement().asString().contains("đủ 100 câu");
        assertThat(service.history(owner,0,50).totalElements()).isEqualTo(21);
        assertThat(service.assigned(latest()).questions()).hasSize(4);
        now.set(now.get().plusSeconds(86400));say("/hoc 5");assertThat(service.assigned(latest()).questions()).hasSize(5);
    }
    @Test void hocUsesScheduleOrProfileAndExplainsBadOrEmptyChoices() {
        available();assertThat(say("/hoc")).singleElement().asString().contains("Đã hết câu mới Từ vựng B2");
        verify(bank).newQuestions(eq(owner),eq(StudyArea.VOCABULARY),eq(EnglishLevel.B2),eq(3),anySet());
        schedule(TelegramDtos.Purpose.NEW_LEARNING,4,"Asia/Ho_Chi_Minh");say("/hoc");
        verify(bank).newQuestions(eq(owner),eq(StudyArea.GRAMMAR),eq(EnglishLevel.B2),eq(4),anySet());
        say("/hoc đọc C1 5");verify(bank).newQuestions(eq(owner),eq(StudyArea.READING),eq(EnglishLevel.C1),eq(5),anySet());
        assertThat(say("/hoc toán")).singleElement().asString().contains("chưa hiểu");
        assertThat(service.history(owner,0,20).items()).isEmpty();
    }
    @Test void onReviewsDueItemsSkipsUnavailableOnesAndTellsTheNextDueTime() {
        assertThat(say("/on")).singleElement().asString().contains("Chưa có mục ôn nào đến hạn");
        var broken=mistake();now.set(now.get().plusSeconds(5));var good=mistake();
        doReturn(Optional.empty()).when(bank).telegramVariant(eq(broken.getKnowledgeKey()),any(),any(),any());
        assertThat(say("/on")).singleElement().asString().contains("Ôn tập: Ngữ pháp B2","Lần này có 1 mục cần ôn");
        assertThat(service.assigned(latest()).questions()).extracting(TelegramDtos.Assigned::knowledgeKey).containsExactly(good.getKnowledgeKey());
        say("A");now.set(now.get().plusSeconds(11));
        assertThat(say("/on")).singleElement().asString().contains("chưa có câu gửi được");
    }
    @Test void scheduledReviewSkipsAnUnavailableItemInsteadOfDroppingTheWholeSet() {
        var broken=mistake();now.set(now.get().plusSeconds(5));var good=mistake();
        doReturn(Optional.empty()).when(bank).telegramVariant(eq(broken.getKnowledgeKey()),any(),any(),any());
        schedule(TelegramDtos.Purpose.REVIEW,3,"UTC");now.set(service.settings(owner).schedule().nextRunAt());service.prepare(owner);worker.flush();
        assertThat(service.assigned(latest()).questions()).extracting(TelegramDtos.Assigned::knowledgeKey).containsExactly(good.getKnowledgeKey());
    }
    @Test void scheduleCommandsShowPauseAndResumeInTheLearnersTimeZone() {
        assertThat(say("/lich")).singleElement().asString().contains("chưa đặt lịch");assertThat(say("/tieptuc")).singleElement().asString().contains("chưa đặt lịch");
        assertThat(say("/tamdung")).singleElement().asString().contains("chưa đặt lịch");
        schedule(TelegramDtos.Purpose.REVIEW,3,"Asia/Ho_Chi_Minh");
        assertThat(say("/lich")).singleElement().asString().contains("đang bật","20:30, mỗi ngày","Asia/Ho_Chi_Minh","Ôn tập: Ngữ pháp B2, 3 câu","Lần gửi tới: 20:30,");
        say("/tamdung");assertThat(say("/lich")).singleElement().asString().contains("đang tạm dừng","/tieptuc");
        now.set(now.get().plusSeconds(5*86400));assertThat(say("/tieptuc")).singleElement().asString().contains("đang bật");
        assertThat(service.settings(owner).schedule().nextRunAt()).isAfter(now.get()).isBefore(now.get().plusSeconds(86400));
    }
    @Test void helpAndUnknownCommandsAnswerAndUnlinkedChatsAreInvitedToConnect() {
        assertThat(say("/help")).singleElement().asString().contains("/hoc","/on","/de","/thongke","/lich","/tamdung","/tieptuc");
        assertThat(say("/start")).singleElement().asString().contains("Cách trả lời");
        assertThat(say("/abc")).singleElement().asString().contains("không có lệnh");
        long other=IDS.incrementAndGet();updates.process(message(other,"/hoc",null));worker.flush();
        assertThat(outgoing.findByChatIdAndStatusOrderByAvailableAtAscIdAsc(other,"SENT")).singleElement().satisfies(row->assertThat(TelegramMessage.body(row.getContent()).get("text").toString()).contains("chưa liên kết"));
    }
    @Test void statisticsCountStreaksInTheScheduleZoneForBotAndWebOnly() throws Exception {
        assertThat(say("/thongke")).singleElement().asString().contains("chưa làm xong đề nào");
        schedule(TelegramDtos.Purpose.NEW_LEARNING,1,"Asia/Ho_Chi_Minh");
        LocalDate day=now.get().atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toLocalDate();
        // 23:30 and 00:30 in Viet Nam are one UTC day but two local days.
        now.set(day.atTime(23,30).atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toInstant());lesson(LearningFixtures.choice());say("A");
        now.set(day.plusDays(1).atTime(0,30).atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toInstant());lesson(LearningFixtures.choice());say("B");
        var stats=service.statistics(owner);
        assertThat(stats.currentStreakDays()).isEqualTo(2);assertThat(stats.answeredQuestions()).isEqualTo(2);assertThat(stats.correctAnswers()).isEqualTo(1);assertThat(stats.practisedToday()).isTrue();
        assertThat(say("/thongke")).singleElement().asString().contains("Chuỗi ngày học: 2 ngày","Đã làm 2 đề, 2 câu, đúng 1 câu (50%)");
        mvc.perform(get("/api/telegram/statistics").with(learner(owner))).andExpect(status().isOk()).andExpect(jsonPath("$.currentStreakDays").value(2)).andExpect(jsonPath("$.timezone").value("Asia/Ho_Chi_Minh")).andExpect(jsonPath("$.lastSevenDays.length()").value(7));
        mvc.perform(get("/api/telegram/statistics").with(learner(account()))).andExpect(status().isOk()).andExpect(jsonPath("$.gradedDeliveries").value(0));
        mvc.perform(get("/api/telegram/statistics")).andExpect(status().isUnauthorized());
    }
    @Test void nextButtonsRequestLessonsWithTheSameLimits() {
        var d=lesson(LearningFixtures.choice());say("A");
        assertThat(sent()).last().satisfies(row->assertThat(row.getContent()).contains("\"callback_data\":\"hoc\"","\"callback_data\":\"on\""));
        assertThat(updates.process(tap(user,"hoc")).text()).isNull();worker.flush();assertThat(texts()).last().asString().contains("Đợi 10 giây");
        now.set(now.get().plusSeconds(11));available(LearningFixtures.choice());
        assertThat(updates.process(tap(user,"hoc")).text()).isEqualTo("Bot đang gửi bài.");assertThat(latest().getId()).isNotEqualTo(d.getId());
    }
    @Test void withdrawnQuestionClosesTheLessonInsteadOfFailingTheWebhook() {
        var d=lesson(LearningFixtures.choice());doReturn(Optional.empty()).when(bank).find(any());
        assertThat(updates.process(tap(user,choose(d,1,0))).text()).contains("đã được gỡ");
        assertThat(fresh(d).getStatus()).isEqualTo("CANCELLED");assertThat(say("A")).singleElement().asString().contains("Không có câu nào chờ");
    }
    @Test void tapProvesAnUnconfirmedMessageArrivedAndOtherQuestionsAreStillSent() {
        available(LearningFixtures.choice(),LearningFixtures.choice());updates.process(message(user,"/hoc 2",null));
        var first=queue.claim().orElseThrow();queue.acknowledge(first.id(),null,new TelegramGateway.SendFailure("TRANSPORT_UNKNOWN",null,true));worker.flush();
        var d=latest();assertThat(d.getStatus()).isEqualTo("UNCERTAIN");
        updates.process(tap(user,choose(d,1,0)));updates.process(tap(user,choose(d,2,0)));
        assertThat(fresh(d).getStatus()).isEqualTo("GRADED");
    }
    @Test void rateLimitedQuestionKeepsTheReadingOrder() {
        available(LearningFixtures.choice(),LearningFixtures.choice(),LearningFixtures.choice());updates.process(message(user,"/hoc 3",null));
        var first=queue.claim().orElseThrow();assertThat(TelegramMessage.position(first.content())).isEqualTo(1);
        queue.acknowledge(first.id(),null,new TelegramGateway.SendFailure("RATE_LIMITED",12,false));assertThat(queue.claim()).isEmpty();
        now.set(now.get().plusSeconds(13));
        for(int position=1;position<=3;position++) { var next=queue.claim().orElseThrow();assertThat(TelegramMessage.position(next.content())).isEqualTo(position);queue.acknowledge(next.id(),IDS.incrementAndGet(),null); }
        assertThat(latest().getStatus()).isEqualTo("SENT");
    }
    @Test void oldPlainRowsAndSnapshotsWithoutNewFieldsStillWork() throws Exception {
        var d=lesson(LearningFixtures.choice());
        var legacy=mapper.readTree(d.getQuestionsJson());assertThat(legacy.has("answers")).isFalse();((com.fasterxml.jackson.databind.node.ObjectNode)legacy).remove("onDemand");
        var row=transaction.execute(tx->{deliveries.findById(d.getId()).orElseThrow().assign(legacy.toString());
            return outgoing.save(new TelegramOutgoing(owner,links.findById(owner).orElseThrow().getGeneration(),d.getId(),user,"sendMessage","Lượt cũ {\"text\":1}",true,now.get()));});
        worker.flush();verify(gateway).send("sendMessage",user,"Lượt cũ {\"text\":1}");
        assertThat(say("A",outgoing.findById(row.getId()).orElseThrow().getMessageId())).singleElement().asString().contains("Đúng rồi");
    }
    @Test void webhookBodyCarriesTheButtonReply() throws Exception {
        var d=lesson(LearningFixtures.choice());
        String body="{\"update_id\":"+IDS.incrementAndGet()+",\"callback_query\":{\"id\":\"4382\",\"from\":{\"id\":"+user+",\"is_bot\":false,\"first_name\":\"M\"},\"chat_instance\":\"1\",\"data\":\""+choose(d,1,0)
                +"\",\"message\":{\"message_id\":9,\"date\":0,\"chat\":{\"id\":"+user+",\"type\":\"private\"}}}}";
        mvc.perform(post("/api/telegram/webhook").header("X-Telegram-Bot-Api-Secret-Token","a".repeat(32)).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk())
                .andExpect(content().json("{\"method\":\"answerCallbackQuery\",\"callback_query_id\":\"4382\",\"text\":\"Đã chấm: đúng 1/1 câu.\"}",org.springframework.test.json.JsonCompareMode.STRICT));
        mvc.perform(post("/api/telegram/webhook").header("X-Telegram-Bot-Api-Secret-Token","a".repeat(32)).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(message(user,"/help",null)))).andExpect(status().isOk())
                .andExpect(content().json("{\"ok\":true}",org.springframework.test.json.JsonCompareMode.STRICT));
        mvc.perform(post("/api/telegram/webhook").contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isForbidden());
    }
}
