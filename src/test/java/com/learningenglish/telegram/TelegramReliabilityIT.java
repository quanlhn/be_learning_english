package com.learningenglish.telegram;

import java.time.*;
import java.util.*;
import com.learningenglish.account.*;
import com.learningenglish.learning.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Lost messages, outages, stray texts and repeated lessons. */
class TelegramReliabilityIT extends TelegramBotSupport {
    static final TelegramGateway.SendFailure REJECTED=new TelegramGateway.SendFailure("PROVIDER_REJECTED",null,false),OFFLINE=new TelegramGateway.SendFailure("PROVIDER_UNREACHABLE",60,false);
    void pass() { queue.acknowledge(queue.claim().orElseThrow().id(),IDS.incrementAndGet(),null); }
    void fail(TelegramGateway.SendFailure failure) { queue.acknowledge(queue.claim().orElseThrow().id(),null,failure); }
    TelegramDelivery scheduled(TelegramDtos.Purpose purpose,int count) { schedule(purpose,count,"UTC");return nextSlot(); }
    TelegramDelivery nextSlot() { now.set(service.settings(owner).schedule().nextRunAt());service.prepare(owner);return latest(); }
    TelegramDelivery three() { available(LearningFixtures.choice(),LearningFixtures.choice(),LearningFixtures.choice());now.set(now.get().plusSeconds(1));updates.process(message(user,"/hoc 3",null));return latest(); }
    String tapText(TelegramDelivery d,int position,int option) { return updates.process(tap(user,choose(d,position,option))).text(); }

    @Test void oneRejectedQuestionKeepsTheLessonAnswerableAndTheRestIsGraded() {
        var d=three();pass();assertThat(tapText(d,1,0)).contains("Đã ghi câu 1");fail(REJECTED);
        assertThat(tapText(d,1,1)).contains("Đã đổi câu 1");worker.flush();
        assertThat(fresh(d).getStatus()).isEqualTo("SENT");assertThat(fresh(d).getReason()).isEqualTo("PARTLY_SENT");
        assertThat(texts()).last().asString().contains("Câu 2 của đề này không gửi được");
        assertThat(tapText(d,3,0)).isEqualTo("Đã chấm: đúng 1/2 câu.");worker.flush();
        assertThat(texts()).last().asString().contains("Câu 2 không gửi được nên không tính","đúng 1/2 câu");
        assertThat(service.delivery(owner,d.getId()).result().answers()).extracting(TelegramDtos.ItemResult::position).containsExactly(1,3);
        assertThat(service.statistics(owner).answeredQuestions()).isEqualTo(2);
    }
    @Test void missingQuestionsAreSentAgainOnRequest() {
        var d=three();pass();fail(REJECTED);fail(REJECTED);worker.flush();
        assertThat(say("/de").toString()).contains("Câu 1/3","Câu 2/3","Câu 3/3");
        assertThat(fresh(d).getReason()).isNull();
        tapText(d,1,0);tapText(d,2,0);assertThat(tapText(d,3,0)).isEqualTo("Đã chấm: đúng 3/3 câu.");
    }
    @Test void learnerWhoAnsweredBeforeTheFailureCanFinishOrFetchWithAButton() {
        var d=three();pass();tapText(d,1,0);fail(REJECTED);fail(REJECTED);worker.flush();
        String id=TelegramFormat.shortId(d.getId());assertThat(sent()).last().satisfies(row->assertThat(row.getContent()).contains("\"d:"+id+"\"","\"f:"+id+"\""));
        assertThat(updates.process(tap(user,"d:"+id)).text()).isEqualTo("Bot đang gửi lại.");fail(REJECTED);fail(REJECTED);
        assertThat(updates.process(tap(connect(account()),"f:"+id)).text()).contains("Không tìm thấy đề");
        assertThat(updates.process(tap(user,"f:"+id)).text()).isEqualTo("Đã chấm: đúng 1/1 câu.");
        assertThat(updates.process(tap(user,"f:"+id)).text()).isEqualTo("Đề này đã chấm: đúng 1/1 câu.");
    }
    @Test void finishButtonDoesNotSkipAQuestionTheLearnerCanSee() {
        var d=three();pass();pass();fail(REJECTED);worker.flush();String id=TelegramFormat.shortId(d.getId());
        assertThat(sent()).last().satisfies(row->assertThat(row.getContent()).contains("\"d:"+id).doesNotContain("\"f:"+id));
        assertThat(updates.process(tap(user,"f:"+id)).text()).contains("chưa trả lời câu nào");tapText(d,1,0);
        assertThat(updates.process(tap(user,"f:"+id)).text()).startsWith("Còn câu 2");assertThat(fresh(d).getStatus()).isEqualTo("SENT");
        assertThat(tapText(d,2,0)).startsWith("Đã chấm");
    }
    @Test void longQuestionWithoutItsLastPartIsNotCountedAsSeen() {
        var p=LearningFixtures.choice();var o=p.prompt();
        var big=new QuestionDefinition(p.type(),new QuestionDefinition.Prompt(o.instruction(),o.text(),"A long English passage. ".repeat(300),o.options(),o.tiles(),o.sentences(),o.errorSegments(),null),p.rules(),"E","X",null);
        available(LearningFixtures.choice(),big);now.set(now.get().plusSeconds(1));updates.process(message(user,"/hoc 2",null));var d=latest();
        int parts=outgoing.findByDeliveryId(d.getId()).size()-1;assertThat(parts).isGreaterThan(1);
        for(int i=0;i<parts;i++) { pass(); }
        assertThat(texts()).last().asString().contains("A long English passage");fail(REJECTED);worker.flush();
        assertThat(fresh(d).getReason()).isEqualTo("PARTLY_SENT");assertThat(texts()).last().asString().contains("Câu 2 của đề này không gửi được");
        assertThat(updates.process(tap(user,"d:"+TelegramFormat.shortId(d.getId()))).text()).isEqualTo("Bot đang gửi lại.");worker.flush();
        assertThat(sent()).last().satisfies(row->assertThat(row.getContent()).contains("\""+choose(d,2,0)+"\""));assertThat(queue.progress(fresh(d)).shown()).containsExactlyInAnyOrder(1,2);
        tapText(d,1,0);assertThat(tapText(d,2,0)).isEqualTo("Đã chấm: đúng 2/2 câu.");
    }
    @Test void pauseAndScheduleChangeLeaveAStartedLessonAlone() {
        available(LearningFixtures.choice(),LearningFixtures.choice(),LearningFixtures.choice());var d=scheduled(TelegramDtos.Purpose.NEW_LEARNING,3);
        pass();tapText(d,1,0);fail(new TelegramGateway.SendFailure("RATE_LIMITED",30,false));
        service.pause(owner);schedule(TelegramDtos.Purpose.REVIEW,1,"UTC");service.pause(owner);now.set(now.get().plusSeconds(31));worker.flush();
        assertThat(fresh(d).getStatus()).isEqualTo("SENT");assertThat(outgoing.findByDeliveryId(d.getId())).allMatch(row->row.getStatus().equals("SENT"));
        tapText(d,2,0);assertThat(tapText(d,3,0)).isEqualTo("Đã chấm: đúng 3/3 câu.");
    }
    @Test void lessonThatNeverArrivedIsReportedAndItsQuestionsStayNew() {
        var d=three();fail(REJECTED);fail(REJECTED);fail(REJECTED);worker.flush();
        assertThat(fresh(d).getStatus()).isEqualTo("FAILED");assertThat(texts()).last().asString().contains("Có một đề không gửi được","/hoc");
    }

    @Test void withdrawnLessonStaysClosedWhenItsLastMessageIsConfirmedLate() {
        var d=three();pass();var inFlight=queue.claim().orElseThrow();doReturn(Optional.empty()).when(bank).find(any());
        assertThat(tapText(d,1,0)).contains("đã được gỡ");queue.acknowledge(inFlight.id(),IDS.incrementAndGet(),null);
        assertThat(fresh(d).getStatus()).isEqualTo("CANCELLED");assertThat(queue.claim()).isEmpty();
    }
    @Test void answersSentAheadOfTheQuestionsStopTheRestOfTheLesson() {
        var d=three();pass();updates.process(message(user,"1=A 2=B 3=A",messageOf(d,1)));worker.flush();
        assertThat(service.delivery(owner,d.getId()).result().totalQuestions()).isEqualTo(3);
        assertThat(texts()).last().asString().contains("đúng 2/3 câu");assertThat(texts()).noneMatch(text->text.contains("Câu 3/3"));
    }
    @Test void smallTalkAndForgottenLessonsAreNotGraded() {
        var d=lesson(LearningFixtures.text());
        for(String text:List.of("ok","hi","ok thanks","cảm ơn bạn","hoc","👍")) { assertThat(say(text)).describedAs(text).singleElement().asString().contains("chưa tính tin này là đáp án","1="); }
        assertThat(fresh(d).getStatus()).isEqualTo("SENT");assertThat(inbox.summary(owner).totalItems()).isZero();
        now.set(now.get().plusSeconds(86400));
        assertThat(say("make")).singleElement().asString().contains("hơn 24 giờ","Reply","/de");assertThat(fresh(d).getStatus()).isEqualTo("SENT");
        say("/de");say("make");assertThat(fresh(d).getStatus()).isEqualTo("GRADED");
    }
    @Test void replyAndNumberAlwaysCountAndNoIsAnAnswer() {
        var old=lesson(LearningFixtures.text());long shown=messageOf(old,1);now.set(now.get().plusSeconds(9*86400));say("ok",shown);assertThat(fresh(old).getStatus()).isEqualTo("GRADED");
        for(String text:List.of("1=ok","no","on")) { var d=lesson(LearningFixtures.text());say(text);assertThat(fresh(d).getStatus()).describedAs(text).isEqualTo("GRADED"); }
    }
    static final List<String> CHAT=List.of("ok","Ok bot","oke nhé","hi bot","hello","chào bot","cảm ơn","cam on ban","cảm ơn bot nhiều nhé","thanks bot","tks","dạ","vâng ạ","ừ","u","uhm","👍","?","...","hoc","học","on","ôn","de","đề",
            "thong ke","lịch","help","start","ko biet","k biet","khong biet","không biết","kho qua","khó quá","chiu","bo qua","skip","next","tiep","cho minh cau khac","dap an la gi","goi y","hint","I don't know","idk","dung chua","sai roi",
            "mai lam","de sau","bot oi","alo","gui lai","tam dung","xin loi","sorry","wait","good night","ngu ngon","lol","hihi");
    static final List<String> ANSWERS=List.of("at","by","no","an","is","it","too","who","tea","the","so","did","avoid","ceiling","headline","punctual","resignation","used","which","written","on","help","start","hello","'d");
    static QuestionDefinition gap(String answer) {
        return new QuestionDefinition(QuestionType.TEXT_INPUT,LearningFixtures.text().prompt(),new QuestionDefinition.Rules(List.of(answer),null,null,null,null,false,true),"E","X",null);
    }
    /** The two lists come from an independent review; the exceptions are deliberate, see TelegramChatter. */
    @Test void chatIsNotGradedAndRealAnswersAre() {
        assertThat(CHAT).hasSize(61);assertThat(ANSWERS).hasSize(25);List<String> graded=new ArrayList<>(),refused=new ArrayList<>();
        for(String text:CHAT) {
            var d=lesson(gap("made"));var reply=say(text);
            if(fresh(d).getStatus().equals("GRADED")) { graded.add(text); } else { assertThat(reply).describedAs(text).singleElement().asString().contains("chưa tính tin này là đáp án","Reply","1="); }
        }
        for(String text:ANSWERS) {
            var d=lesson(gap(text));say(text);var result=service.delivery(owner,d.getId()).result();
            if(result==null) { refused.add(text);say(text,messageOf(d,1));result=service.delivery(owner,d.getId()).result(); }
            assertThat(result.correctAnswers()).describedAs(text).isEqualTo(1);
        }
        assertThat(graded).containsExactly("on","help","start");assertThat(refused).containsExactly("hello");
    }
    @Test void refusingChatNeverDependsOnTheRightAnswer() {
        for(String text:List.of("hello","next","khong biet")) { for(String key:List.of(text,"made")) { var d=lesson(gap(key));assertThat(say(text)).singleElement().asString().contains("chưa tính tin này");assertThat(fresh(d).getStatus()).isEqualTo("SENT"); } }
    }

    @Test void anOutageOfHoursOnlyDelaysTheLessonAndKeepsItsOrder() {
        available(LearningFixtures.choice(),LearningFixtures.choice(),LearningFixtures.choice());var d=scheduled(TelegramDtos.Purpose.NEW_LEARNING,3);Instant start=now.get();int before=texts().size();
        doThrow(OFFLINE).when(gateway).send(anyString(),anyLong(),anyString());clearInvocations(gateway);
        while(now.get().isBefore(start.plus(Duration.ofHours(6)))) { worker.flush();now.set(now.get().plusSeconds(30)); }
        assertThat(fresh(d).getStatus()).isEqualTo("PREPARED");
        assertThat(mockingDetails(gateway).getInvocations().size()).isBetween(60,90);
        doAnswer(call->IDS.incrementAndGet()).when(gateway).send(anyString(),anyLong(),anyString());now.set(now.get().plusSeconds(300));worker.flush();
        assertThat(texts().subList(before,texts().size())).satisfiesExactly(a->assertThat(a).contains("Câu 1/3"),b->assertThat(b).contains("Câu 2/3"),c->assertThat(c).contains("Câu 3/3"));
        assertThat(fresh(d).getStatus()).isEqualTo("SENT");
    }
    @Test void aReplyThatGetsThroughReleasesWaitingMessagesAtOnce() {
        available(LearningFixtures.choice());var d=scheduled(TelegramDtos.Purpose.NEW_LEARNING,1);
        fail(OFFLINE);now.set(now.get().plusSeconds(3600));fail(OFFLINE);now.set(now.get().plusSeconds(120));
        assertThat(queue.claim()).isEmpty();updates.process(message(user,"/help",null));worker.flush();
        assertThat(fresh(d).getStatus()).isEqualTo("SENT");
    }
    @Test void messagesOlderThanTwelveHoursAreGivenUpTogetherAndUnknownResultsAreNeverRepeated() {
        available(LearningFixtures.choice(),LearningFixtures.choice(),LearningFixtures.choice());var d=scheduled(TelegramDtos.Purpose.NEW_LEARNING,3);fail(OFFLINE);
        now.set(now.get().plus(Duration.ofHours(12)));fail(OFFLINE);
        assertThat(fresh(d).getStatus()).isEqualTo("FAILED");assertThat(fresh(d).getReason()).isEqualTo("PROVIDER_UNREACHABLE");
        assertThat(outgoing.findByDeliveryId(d.getId())).allMatch(row->row.getStatus().equals("FAILED"));
        worker.flush();assertThat(texts()).last().asString().contains("Có một đề không gửi được");
        available(LearningFixtures.choice());now.set(now.get().plusSeconds(11));updates.process(message(user,"/hoc 1",null));fail(new TelegramGateway.SendFailure("TRANSPORT_UNKNOWN",null,true));
        now.set(now.get().plusSeconds(3600));assertThat(queue.claim()).isEmpty();assertThat(latest().getStatus()).isEqualTo("UNCERTAIN");
    }

    @Test void scheduledReviewRepeatsTheOpenOneInsteadOfDuplicatingIt() {
        var item=mistake();var first=scheduled(TelegramDtos.Purpose.REVIEW,1);worker.flush();int before=texts().size();
        var second=nextSlot();worker.flush();
        assertThat(second.getId()).isEqualTo(first.getId());assertThat(texts()).hasSize(before+1).last().asString().contains("Ôn tập: còn 1 câu chưa trả lời");
        say("A");var after=items.findByAccountIdAndKnowledgeKey(owner,item.getKnowledgeKey()).orElseThrow();
        assertThat(after.getCorrectStreak()).isEqualTo(1);assertThat(service.settings(owner).schedule().nextRunAt()).isAfter(now.get());
    }
    @Test void scheduledReviewFillsUpWithNewDueItemsWithoutRepeatingAny() {
        mistake();mistake();var first=scheduled(TelegramDtos.Purpose.REVIEW,3);worker.flush();assertThat(service.assigned(first).questions()).hasSize(2);tapText(first,1,0);
        for(int i=0;i<5;i++) { now.set(now.get().plusSeconds(1));mistake(); }
        int before=texts().size();var second=nextSlot();worker.flush();
        assertThat(second.getId()).isNotEqualTo(first.getId());
        assertThat(texts().subList(before,texts().size())).satisfiesExactly(a->assertThat(a).contains("còn 1 câu chưa trả lời","Câu 2/2"),b->assertThat(b).contains("thuộc đề ôn trước"),
                c->assertThat(c).contains("Đề có 2 câu","Câu 1/2").doesNotContain("Lần này có"),d->assertThat(d).contains("Câu 2/2"));
        var keys=new ArrayList<>(service.assigned(second).questions().stream().map(TelegramDtos.Assigned::knowledgeKey).toList());keys.add(service.assigned(first).questions().get(1).knowledgeKey());
        assertThat(keys).hasSize(3).doesNotHaveDuplicates();
        // Next day: the three open questions of both lessons come back and nothing new is added.
        before=texts().size();assertThat(nextSlot().getId()).isEqualTo(second.getId());worker.flush();assertThat(texts()).hasSize(before+3);
        tapText(first,2,0);assertThat(fresh(first).getStatus()).isEqualTo("GRADED");
    }
    @Test void newDueItemsAreNotMixedUpWithAnOpenReview() {
        mistake();say("/on");var first=latest();var other=fixtures.question(StudyArea.READING,EnglishLevel.B2,LearningFixtures.choice(),"other-"+UUID.randomUUID());
        transaction.executeWithoutResult(tx->inbox.recordMistake(owner,new com.learningenglish.review.MistakeSource(other.getKnowledgeKey(),"R",other.getArea(),other.getLevel(),null,other.getId(),UUID.randomUUID(),now.get(),com.learningenglish.review.ReviewSource.TELEGRAM,null,null)));
        now.set(now.get().plusSeconds(11));assertThat(say("/on nghe")).singleElement().asString().contains("Không có mục ôn nào đến hạn đúng lựa chọn này");
        assertThat(say("/on đọc")).singleElement().asString().contains("Ôn tập: Đọc B2");assertThat(latest().getId()).isNotEqualTo(first.getId());
        assertThat(service.assigned(latest()).questions()).extracting(TelegramDtos.Assigned::knowledgeKey).containsExactly(other.getKnowledgeKey());
    }
    @Test void onlyADueItemMovesForward() {
        var item=mistake();say("/on");say("A");Instant due=items.findByAccountIdAndKnowledgeKey(owner,item.getKnowledgeKey()).orElseThrow().getDueAt();
        now.set(now.get().plusSeconds(11));var q=bank.get(item.getId());doReturn(List.of(q)).when(bank).newQuestions(eq(owner),any(),any(),anyInt(),anySet());say("/hoc 1");say("A");
        var after=items.findByAccountIdAndKnowledgeKey(owner,item.getKnowledgeKey()).orElseThrow();
        assertThat(after.getDueAt()).isEqualTo(due);assertThat(after.getCorrectStreak()).isEqualTo(1);assertThat(service.statistics(owner).gradedDeliveries()).isEqualTo(2);
    }

    @Test void privateRecordingsAreCalledWebOnlyInsteadOfFinished() {
        doReturn(List.of()).when(bank).newQuestions(eq(owner),any(),any(),anyInt(),anySet());
        fixtures.question(StudyArea.PRONUNCIATION,EnglishLevel.B1,privateAudio(),"private-"+UUID.randomUUID());
        doCallRealMethod().when(bank).telegramReady(any(),any());
        assertThat(say("/hoc phát âm B1")).singleElement().asString().contains("Phần Phát âm hiện chỉ học được trên web").doesNotContain("hết câu mới");
        service.saveSchedule(owner,new TelegramDtos.ScheduleRequest(EnumSet.allOf(DayOfWeek.class),LocalTime.of(20,30),"UTC",StudyArea.PRONUNCIATION,EnglishLevel.B1,TelegramDtos.Purpose.NEW_LEARNING,1,true));
        var skipped=nextSlot();worker.flush();
        assertThat(skipped.getReason()).isEqualTo("CONTENT_UNAVAILABLE");assertThat(texts()).last().asString().contains("chỉ học được trên web","đổi kỹ năng");
    }
    static QuestionDefinition privateAudio() {
        var d=LearningFixtures.listening();var p=d.prompt();
        return new QuestionDefinition(d.type(),new QuestionDefinition.Prompt(p.instruction(),p.text(),p.context(),p.options(),p.tiles(),p.sentences(),p.errorSegments(),"/api/learning/media/"+UUID.randomUUID()),d.rules(),d.explanation(),d.example(),d.transcript());
    }
    @Test void whenKnowledgeRunsOutUnusedQuestionsFollowLeastRecentFirst() {
        // Real selection: two knowledge keys with three questions each.
        String a="round-a-"+UUID.randomUUID(),b="round-b-"+UUID.randomUUID();
        for(int i=1;i<=3;i++) { for(String key:List.of(a,b)) { fixtures.version(key,i,StudyArea.READING,EnglishLevel.C2,LearningFixtures.choice(),key,true); } }
        List<String> keys=new ArrayList<>();Set<UUID> versions=new HashSet<>();
        for(int round=0;round<40 && versions.size()<6;round++) {
            now.set(now.get().plusSeconds(61));say("/hoc đọc C2 1");
            for(var q:service.assigned(latest()).questions()) { if(Set.of(a,b).contains(q.knowledgeKey())) { keys.add(q.knowledgeKey());assertThat(versions.add(q.versionId())).isTrue(); } }
            updates.process(tap(user,choose(latest(),1,0)));
        }
        assertThat(versions).hasSize(6);assertThat(new HashSet<>(keys.subList(0,2))).hasSize(2);assertThat(keys.subList(2,4)).isEqualTo(keys.subList(0,2));assertThat(keys.subList(4,6)).isEqualTo(keys.subList(0,2));
    }
}
