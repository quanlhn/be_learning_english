package com.learningenglish.telegram;

import java.time.*;
import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learningenglish.account.*;
import com.learningenglish.learning.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Several times a day, reminders, quiet hours and check marks on buttons. */
class TelegramScheduleIT extends TelegramBotSupport {
    static final TelegramGateway.SendFailure REJECTED=new TelegramGateway.SendFailure("PROVIDER_REJECTED",null,false),OFFLINE=new TelegramGateway.SendFailure("PROVIDER_UNREACHABLE",60,false),
            LIMITED=new TelegramGateway.SendFailure("RATE_LIMITED",30,false);
    record Edit(long message,List<String> labels) { }
    final List<Edit> edits=new ArrayList<>();
    @Autowired TelegramScheduleRepository schedules;
    /** The worker serves every account in the shared test database, so schedules left by other tests are paused first. */
    @BeforeEach void onlyThisLearner() {
        transaction.executeWithoutResult(tx->schedules.findAll().forEach(TelegramSchedule::pause));
        for(int i=0;i<20 && !(service.dueReminders().isEmpty() && outgoing.findByStatusAndAvailableAtLessThanEqualOrderByAvailableAtAscIdAsc("PENDING",now.get(),PageRequest.of(0,1)).isEmpty());i++) { worker.tick(); }
    }
    @BeforeEach void collectEdits() {
        edits.clear();
        when(gateway.send(eq("editMessageReplyMarkup"),anyLong(),anyString())).thenAnswer(call->{
            var body=new ObjectMapper().valueToTree(TelegramMessage.body(call.getArgument(2)));List<String> labels=new ArrayList<>();
            body.at("/reply_markup/inline_keyboard").forEach(row->row.forEach(button->labels.add(button.path("text").asText())));
            edits.add(new Edit(body.path("message_id").asLong(),labels));return body.path("message_id").asLong();
        });
    }
    void save(TelegramDtos.Purpose purpose,int count,Integer reminder,String quietFrom,String quietTo,String... times) {
        service.saveSchedule(owner,new TelegramDtos.ScheduleRequest(EnumSet.allOf(DayOfWeek.class),null,Arrays.stream(times).map(LocalTime::parse).toList(),"UTC",StudyArea.GRAMMAR,EnglishLevel.B2,purpose,count,true,
                reminder,quietFrom==null?null:LocalTime.parse(quietFrom),quietTo==null?null:LocalTime.parse(quietTo)));
    }
    /** The next moment with this UTC time. */
    void at(String time) { var next=now.get().atZone(ZoneOffset.UTC).with(LocalTime.parse(time)).toInstant();now.set(next.isAfter(now.get())?next:next.plusSeconds(86400)); }
    int tick() { int before=texts().size();worker.tick();return texts().size()-before; }
    String last() { return texts().get(texts().size()-1); }
    void choices(int count) { available(java.util.stream.Stream.generate(LearningFixtures::choice).limit(count).toArray(QuestionDefinition[]::new)); }
    String answer(TelegramDelivery d,int position,int option) { return updates.process(tap(user,choose(d,position,option))).text(); }

    @Test void everyTimeOfTheDaySendsItsOwnLesson() {
        choices(1);save(TelegramDtos.Purpose.NEW_LEARNING,1,null,null,null,"20:30","07:00","12:15","07:00");
        var saved=service.settings(owner).schedule();
        assertThat(saved.times()).containsExactly(LocalTime.of(7,0),LocalTime.of(12,15),LocalTime.of(20,30));assertThat(saved.time()).isEqualTo(LocalTime.of(7,0));
        List<LocalTime> sent=new ArrayList<>();
        for(int i=0;i<4;i++) { now.set(service.settings(owner).schedule().nextRunAt());assertThat(tick()).isEqualTo(1);assertThat(tick()).isZero();sent.add(latest().getScheduledAt().atZone(ZoneOffset.UTC).toLocalTime()); }
        assertThat(sent).containsExactlyInAnyOrder(LocalTime.of(7,0),LocalTime.of(12,15),LocalTime.of(20,30),sent.get(0));
        assertThat(say("/lich")).singleElement().asString().contains("07:00, 12:15, 20:30, mỗi ngày").doesNotContain("Nhắc sau","yên lặng");
    }
    @Test void tenQuestionsAreSentAnsweredAndGraded() {
        choices(10);save(TelegramDtos.Purpose.NEW_LEARNING,10,null,null,null,"07:00");at("07:00");assertThat(tick()).isEqualTo(10);var d=latest();
        for(int i=1;i<10;i++) { assertThat(answer(d,i,0)).contains("Đã ghi câu "+i); }
        assertThat(answer(d,10,0)).isEqualTo("Đã chấm: đúng 10/10 câu.");
        now.set(now.get().plusSeconds(11));say("/hoc 10");assertThat(service.assigned(latest()).questions()).hasSize(10);
        assertThat(say("/hoc 11")).singleElement().asString().contains("1 đến 10");
    }
    @Test void anUnfinishedLessonIsRemindedOnceAndTheButtonBringsItsQuestionsBack() {
        choices(3);save(TelegramDtos.Purpose.NEW_LEARNING,3,60,null,null,"07:00");at("07:00");tick();var d=latest();answer(d,2,0);worker.flush();
        now.set(d.getCreatedAt().plusSeconds(3599));assertThat(tick()).isZero();
        now.set(d.getCreatedAt().plusSeconds(3600));assertThat(tick()).isEqualTo(1);
        assertThat(last()).contains("còn 2 câu chưa trả lời","Đề học mới gửi lúc 07:00");
        assertThat(sent()).last().satisfies(row->{assertThat(row.getContent()).contains("\"d:"+TelegramFormat.shortId(d.getId())+"\"");assertThat(row.getDeliveryId()).isNull();});
        now.set(now.get().plusSeconds(4*3600));assertThat(tick()).isZero();
        assertThat(updates.process(tap(user,"d:"+TelegramFormat.shortId(d.getId()))).text()).isEqualTo("Bot đang gửi lại.");assertThat(tick()).isEqualTo(2);
        now.set(now.get().plusSeconds(4*3600));assertThat(tick()).isZero();
    }
    @Test void finishedPausedUnlinkedOrSwitchedOffLessonsAreNotReminded() {
        choices(1);
        List<Runnable> reasons=List.of(()->{answer(latest(),1,0);worker.flush();},()->service.pause(owner),()->save(TelegramDtos.Purpose.NEW_LEARNING,1,null,null,null,"07:00"),()->service.disconnect(owner));
        for(var reason:reasons) {
            save(TelegramDtos.Purpose.NEW_LEARNING,1,30,null,null,"07:00");at("07:00");assertThat(tick()).isEqualTo(1);reason.run();
            now.set(now.get().plusSeconds(3600));assertThat(tick()).isZero();assertThat(latest().getRemindAt()).isNull();
        }
    }
    @Test void requestedLessonsAreNotReminded() {
        choices(1);save(TelegramDtos.Purpose.NEW_LEARNING,1,30,null,null,"07:00");say("/hoc");assertThat(latest().getRemindAt()).isNull();
    }
    @Test void reminderWaitsUntilTheQuestionsArrivedAndIsDroppedWhenFarTooLate() {
        choices(1);save(TelegramDtos.Purpose.NEW_LEARNING,1,30,null,null,"07:00");at("07:00");Instant slot=now.get();service.prepare(owner);
        queue.acknowledge(queue.claim().orElseThrow().id(),null,OFFLINE);
        now.set(slot.plusSeconds(1800));service.remind(owner);assertThat(latest().getRemindAt()).isEqualTo(slot.plusSeconds(3600));
        now.set(slot.plusSeconds(3000));assertThat(tick()).isEqualTo(1);assertThat(last()).doesNotContain("Nhắc bạn");
        now.set(slot.plusSeconds(3600));assertThat(tick()).isZero();
        now.set(slot.plusSeconds(4800));assertThat(tick()).isEqualTo(1);assertThat(last()).contains("Nhắc bạn");
        at("07:00");tick();now.set(now.get().plusSeconds(13*3600));assertThat(tick()).isZero();assertThat(latest().getRemindAt()).isNull();
    }
    @Test void reviewSentAgainGetsOneReminderForAllItsLessons() {
        mistake();now.set(now.get().plusSeconds(1));say("/on 1");var first=latest();mistake();now.set(now.get().plusSeconds(11));
        save(TelegramDtos.Purpose.REVIEW,3,30,null,null,"07:00");at("07:00");tick();assertThat(latest().getId()).isNotEqualTo(first.getId());
        assertThat(fresh(first).getRemindAt()).isNotNull();now.set(now.get().plusSeconds(1801));
        assertThat(tick()).isEqualTo(1);assertThat(last()).contains("còn 2 câu","Trong 2 đề");
        assertThat(sent()).last().satisfies(row->assertThat(row.getContent()).contains("d:"+TelegramFormat.shortId(first.getId()),"d:"+TelegramFormat.shortId(latest().getId())));
    }

    @Test void quietHoursHoldRemindersAndDropThemWhenAnsweredMeanwhile() {
        choices(1);save(TelegramDtos.Purpose.NEW_LEARNING,1,120,"22:00","06:30","21:00");
        assertThat(say("/lich")).singleElement().asString().contains("Nhắc sau 2 giờ","Giờ yên lặng: 22:00 đến 06:30");
        at("21:00");assertThat(tick()).isEqualTo(1);at("23:00");assertThat(tick()).isZero();at("06:29");assertThat(tick()).isZero();
        at("06:30");assertThat(tick()).isEqualTo(1);assertThat(last()).contains("Nhắc bạn");
        at("21:00");assertThat(tick()).isEqualTo(1);at("23:00");assertThat(tick()).isZero();answer(latest(),1,0);worker.flush();at("06:30");assertThat(tick()).isZero();
    }
    @Test void aLateLessonWaitsForTheEndOfQuietHoursButRequestsDoNot() {
        choices(2);save(TelegramDtos.Purpose.NEW_LEARNING,2,null,"22:00","06:30","21:00");
        at("21:00");at("23:00");assertThat(tick()).isZero(); // The server was down at 21:00.
        assertThat(service.settings(owner).schedule().nextRunAt().atZone(ZoneOffset.UTC).toLocalTime()).isEqualTo(LocalTime.of(6,30));
        assertThat(say("/hoc 2")).hasSize(2);
        at("06:30");assertThat(tick()).isEqualTo(2);assertThat(service.settings(owner).schedule().nextRunAt().atZone(ZoneOffset.UTC).toLocalTime()).isEqualTo(LocalTime.of(21,0));
    }
    @Test void aLessonStuckOfflineIsNotReleasedDuringQuietHoursAndKeepsItsOrder() {
        choices(3);save(TelegramDtos.Purpose.NEW_LEARNING,3,null,"22:00","06:30","21:58");at("21:58");service.prepare(owner);var d=latest();
        queue.acknowledge(queue.claim().orElseThrow().id(),null,OFFLINE);at("22:10");
        assertThat(say("/help")).singleElement().asString().contains("Cách trả lời");assertThat(fresh(d).getStatus()).isEqualTo("PREPARED");
        at("06:30");now.set(now.get().plusSeconds(1));assertThat(tick()).isEqualTo(3); // Held rows are a microsecond apart.
        assertThat(sent().stream().filter(row->d.getId().equals(row.getDeliveryId())).sorted(Comparator.comparing(TelegramOutgoing::getMessageId)).map(row->TelegramMessage.position(row.getContent()))).containsExactly(1,2,3);
    }

    /** Queues a reminder that cannot be sent yet because the connection is lost. */
    TelegramDelivery reminderStuckOffline(String quietFrom,String quietTo) {
        choices(2);save(TelegramDtos.Purpose.NEW_LEARNING,2,60,quietFrom,quietTo,"20:30");at("20:30");assertThat(tick()).isEqualTo(2);var d=latest();
        now.set(now.get().plusSeconds(3601));service.remind(owner);var row=queue.claim().orElseThrow();assertThat(row.content()).contains("Nhắc bạn");queue.acknowledge(row.id(),null,OFFLINE);return d;
    }
    @Test void aReminderDelayedByAnOutageIsCheckedAgainBeforeItLeaves() {
        reminderStuckOffline("22:00","06:30");at("22:43");assertThat(tick()).isZero();assertThat(tick()).isZero();at("06:30");assertThat(tick()).isEqualTo(1);assertThat(last()).contains("còn 2 câu");
        reminderStuckOffline(null,null);service.pause(owner);now.set(now.get().plusSeconds(600));assertThat(tick()).isZero();assertThat(tick()).isZero();
        var d=reminderStuckOffline(null,null);answer(d,1,0);now.set(now.get().plusSeconds(600));assertThat(tick()).isZero();assertThat(tick()).isEqualTo(1);assertThat(last()).contains("còn 1 câu");
        d=reminderStuckOffline(null,null);answer(d,1,0);answer(d,2,0);now.set(now.get().plusSeconds(600));assertThat(tick()).isEqualTo(1);assertThat(last()).contains("Kết quả");assertThat(tick()).isZero();
    }
    @Test void aStuckReminderGivesWayToWithdrawalAndToARepeatedLesson() {
        var d=reminderStuckOffline(null,null);transaction.executeWithoutResult(tx->service.withdrawn(deliveries.findById(d.getId()).orElseThrow()));
        now.set(now.get().plusSeconds(600));assertThat(tick()).isZero();assertThat(tick()).isZero();
        mistake();save(TelegramDtos.Purpose.REVIEW,1,30,null,null,"07:00","07:32");at("07:00");Instant slot=now.get();assertThat(tick()).isEqualTo(1);
        now.set(slot.plusSeconds(1801));service.remind(owner);queue.acknowledge(queue.claim().orElseThrow().id(),null,OFFLINE);
        at("07:32");tick();now.set(now.get().plusSeconds(120));tick();now.set(now.get().plusSeconds(1801));tick();now.set(now.get().plusSeconds(1801));tick();
        assertThat(sent().stream().filter(row->row.getAvailableAt().isAfter(slot) && row.getContent().contains("Nhắc bạn"))).hasSize(1);
    }
    @Test void aReminderWaitsForQuestionsThatAreStillOnTheirWay() {
        choices(2);save(TelegramDtos.Purpose.NEW_LEARNING,2,60,null,null,"15:00");at("15:00");Instant slot=now.get();service.prepare(owner);
        queue.acknowledge(queue.claim().orElseThrow().id(),IDS.incrementAndGet(),null);queue.acknowledge(queue.claim().orElseThrow().id(),null,OFFLINE);
        now.set(slot.plusSeconds(3600));service.remind(owner);assertThat(outgoing.findByChatIdAndStatusOrderByAvailableAtAscIdAsc(user,"PENDING")).noneMatch(row->row.getContent().contains("Nhắc bạn"));
        assertThat(tick()).isEqualTo(1);assertThat(last()).contains("Câu 2/2");now.set(slot.plusSeconds(7300));assertThat(tick()).isEqualTo(1);assertThat(last()).contains("Nhắc bạn");
    }
    @Test void aHeldLessonDoesNotBlockDeOrExpireAndOnExplainsTheWait() {
        for(int i=0;i<3;i++) { mistake();now.set(now.get().plusSeconds(1)); }
        save(TelegramDtos.Purpose.REVIEW,3,null,"22:00","06:30","20:30");at("20:30");service.prepare(owner);var d=latest();queue.acknowledge(queue.claim().orElseThrow().id(),null,OFFLINE);
        at("22:10");assertThat(tick()).isZero();assertThat(say("/on")).singleElement().asString().contains("đang đợi hết giờ yên lặng","06:30");
        at("06:30");queue.acknowledge(queue.claim().orElseThrow().id(),null,OFFLINE);assertThat(fresh(d).getStatus()).isEqualTo("PREPARED");
        now.set(now.get().plusSeconds(120));assertThat(tick()).isEqualTo(3);
    }
    @Test void messagesHeldForTheMorningDoNotCountAsJustSent() {
        choices(10);say("/hoc 10");var d=latest();answer(d,1,0);worker.flush();now.set(now.get().plusSeconds(11));
        save(TelegramDtos.Purpose.NEW_LEARNING,10,null,"22:00","06:30","21:00");at("21:00");service.prepare(owner);at("22:00");assertThat(tick()).isZero();
        now.set(now.get().plusSeconds(120));assertThat(say("/de")).hasSize(9);
    }

    @Test void choosingMarksTheButtonAndChangingMovesTheMark() {
        var d=lesson(LearningFixtures.choice(),LearningFixtures.choice());long shown=messageOf(d,1);
        answer(d,1,0);worker.flush();assertThat(edits).anySatisfy(edit->{assertThat(edit.message()).isEqualTo(shown);assertThat(edit.labels()).startsWith("✓ A","B");});
        edits.clear();answer(d,1,1);worker.flush();assertThat(edits).anySatisfy(edit->{assertThat(edit.message()).isEqualTo(shown);assertThat(edit.labels()).startsWith("A","✓ B");});
        edits.clear();say("2=A");worker.flush();assertThat(edits).singleElement().satisfies(edit->{assertThat(edit.message()).isEqualTo(messageOf(d,2));assertThat(edit.labels()).startsWith("✓ A");});
        assertThat(outgoing.findByChatIdAndMessageId(user,shown).orElseThrow().getMethod()).isEqualTo("sendMessage");
        assertThat(fresh(d).getStatus()).isEqualTo("GRADED");
    }
    @Test void aFailedMarkIsNotRetriedAndDelaysNothing() {
        var d=lesson(LearningFixtures.choice(),LearningFixtures.choice());
        for(var failure:List.of(LIMITED,REJECTED,OFFLINE)) {
            answer(d,1,failure==REJECTED?1:0);var edit=queue.claim().orElseThrow();assertThat(edit.method()).isEqualTo("editMessageReplyMarkup");
            for(var claimed=Optional.of(edit);claimed.isPresent();claimed=queue.claim()) { queue.acknowledge(claimed.get().id(),null,failure); }
        }
        assertThat(say("/de")).hasSize(1);assertThat(fresh(d).getStatus()).isEqualTo("SENT");
        answer(d,2,0);assertThat(queue.claim().orElseThrow().method()).isEqualTo("sendMessage"); // The result goes before the marks.
    }
    @Test void aMarkAfterALostQuestionDoesNotRepeatTheNotice() {
        choices(3);now.set(now.get().plusSeconds(1));updates.process(message(user,"/hoc 3",null));var d=latest();
        queue.acknowledge(queue.claim().orElseThrow().id(),IDS.incrementAndGet(),null);queue.acknowledge(queue.claim().orElseThrow().id(),null,REJECTED);now.set(now.get().plusSeconds(1));queue.acknowledge(queue.claim().orElseThrow().id(),IDS.incrementAndGet(),null);now.set(now.get().plusSeconds(1));worker.flush();
        assertThat(last()).contains("Câu 2 của đề này không gửi được");int before=texts().size();answer(d,1,0);worker.flush();
        assertThat(texts()).hasSize(before);assertThat(edits).isNotEmpty();
    }
}
