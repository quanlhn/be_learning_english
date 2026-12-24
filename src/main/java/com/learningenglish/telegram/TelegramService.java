package com.learningenglish.telegram;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.learningenglish.account.*;
import com.learningenglish.learning.*;
import com.learningenglish.review.ReviewInboxService;
import com.learningenglish.shared.error.ResourceNotFoundException;
import com.learningenglish.shared.json.SnapshotJson;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Links, schedules, lesson selection and history. Mutations take the Telegram guard, then the owner lock. */
@Service
@Transactional(readOnly=true)
public class TelegramService {
    static final int REQUESTED_QUESTIONS_PER_DAY=100;
    private static final Duration REQUEST_COOLDOWN=Duration.ofSeconds(10);
    private static final int MESSAGES_PER_MINUTE=20,DEFAULT_COUNT=3,OPEN_LESSONS=100,DUE_ITEMS=100;
    /** A tap or reply proves that the learner saw the question, even when the send was never confirmed. */
    static final Set<String> ANSWERABLE=Set.of("PREPARED","SENT","UNCERTAIN");
    private final TelegramGuardRepository guard;
    private final TelegramLinkRepository links;
    private final TelegramLinkTokenRepository tokens;
    private final TelegramScheduleRepository schedules;
    private final TelegramDeliveryRepository deliveries;
    private final TelegramOutgoingRepository outgoing;
    private final TelegramQueue queue;
    private final AccountService accounts;
    private final QuestionBank bank;
    private final ReviewInboxService review;
    private final TelegramTimes times;
    private final TelegramFormat format;
    private final TelegramProperties properties;
    private final SnapshotJson json;
    private final Clock clock;
    public TelegramService(TelegramGuardRepository guard,TelegramLinkRepository links,TelegramLinkTokenRepository tokens,
            TelegramScheduleRepository schedules,TelegramDeliveryRepository deliveries,TelegramOutgoingRepository outgoing,TelegramQueue queue,
            AccountService accounts,QuestionBank bank,ReviewInboxService review,TelegramTimes times,TelegramFormat format,
            TelegramProperties properties,SnapshotJson json,Clock clock) {
        this.guard=guard;this.links=links;this.tokens=tokens;this.schedules=schedules;this.deliveries=deliveries;this.outgoing=outgoing;
        this.queue=queue;this.accounts=accounts;this.bank=bank;this.review=review;this.times=times;
        this.format=format;this.properties=properties;this.json=json;this.clock=clock;
    }
    public TelegramDtos.Settings settings(UUID owner) {
        var link=links.findById(owner).orElse(null);
        return new TelegramDtos.Settings(properties.enabled(),link!=null&&link.linked(),properties.botUsername(),
                link==null?null:link.getUsername(),link==null?null:link.getLinkedAt(),schedules.findById(owner).map(TelegramSchedule::view).orElse(null));
    }
    @Transactional
    public TelegramDtos.LinkChallenge challenge(UUID owner) {
        available();lock(owner);
        var link=links.findById(owner).orElseGet(()->links.save(new TelegramLink(owner)));
        if(link.linked()) { throw conflict("TELEGRAM_ALREADY_LINKED","Disconnect the current Telegram account first."); }
        tokens.findByAccountIdAndConsumedFalse(owner).forEach(TelegramLinkToken::consume);
        byte[] bytes=new byte[32]; new SecureRandom().nextBytes(bytes);
        String token=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant expires=clock.instant().plus(properties.linkTtl());
        tokens.save(new TelegramLinkToken(hash(token),owner,expires));
        return new TelegramDtos.LinkChallenge("https://t.me/"+properties.botUsername()+"?start="+token,expires);
    }
    @Transactional
    public TelegramDtos.Settings saveSchedule(UUID owner,TelegramDtos.ScheduleRequest request) {
        available();lock(owner);
        if(!accounts.getProfile(owner).levelConfigured()) { throw conflict("LEVEL_REQUIRED","Choose a learning level first."); }
        var link=links.findById(owner).orElse(null);
        if(link==null || !link.linked()) { throw conflict("TELEGRAM_NOT_LINKED","Connect Telegram before configuring a schedule."); }
        Instant next=times.next(request,clock.instant());
        queue.cancelPending(owner,"SCHEDULE_CHANGED");
        var schedule=schedules.findById(owner).orElseGet(()->new TelegramSchedule(owner));
        schedule.replace(request,next);schedules.save(schedule);
        return settings(owner);
    }
    @Transactional
    public TelegramDtos.Settings pause(UUID owner) {
        lock(owner);schedules.findById(owner).ifPresent(TelegramSchedule::pause);queue.cancelPending(owner,"PAUSED");return settings(owner);
    }
    /** Turns the saved schedule on again; settings show no schedule when there is none to resume. */
    @Transactional
    public TelegramDtos.Settings resume(UUID owner) {
        available();lock(owner);
        schedules.findById(owner).filter(schedule->!schedule.isEnabled()).ifPresent(schedule->schedule.resume(times.next(schedule.request(),clock.instant())));
        return settings(owner);
    }
    @Transactional
    public void disconnect(UUID owner) {
        lock(owner);schedules.findById(owner).ifPresent(TelegramSchedule::pause);
        queue.cancelPending(owner,"UNLINKED");tokens.findByAccountIdAndConsumedFalse(owner).forEach(TelegramLinkToken::consume);
        links.findById(owner).ifPresent(TelegramLink::disconnect);
    }
    public TelegramDtos.History history(UUID owner,int page,int size) {
        var rows=deliveries.findByAccountIdOrderByCreatedAtDescIdDesc(owner,PageRequest.of(page,size));
        return new TelegramDtos.History(rows.map(this::view).getContent(),page,size,rows.getTotalElements());
    }
    public TelegramDtos.DeliveryView delivery(UUID owner,UUID id) {
        return view(deliveries.findByIdAndAccountId(id,owner).orElseThrow(()->new ResourceNotFoundException("Telegram delivery not found.")));
    }
    public TelegramDtos.Statistics statistics(UUID owner) {
        var graded=deliveries.graded(owner).stream().map(row->{
            var totals=json.read(row.getResultJson(),Totals.class);
            return new TelegramStats.Graded(row.getGradedAt(),totals.totalQuestions(),totals.correctAnswers());
        }).toList();
        return TelegramStats.of(graded,zone(owner),clock.instant());
    }
    @JsonIgnoreProperties(ignoreUnknown=true)
    record Totals(int totalQuestions,int correctAnswers) { }
    public ZoneId zone(UUID owner) { return schedules.findById(owner).map(schedule->ZoneId.of(schedule.request().timezone())).orElse(TelegramTimes.DEFAULT_ZONE); }
    public List<UUID> dueOwners() {
        if(!properties.enabled()) { return List.of(); }
        return schedules.findByEnabledTrueAndNextRunAtLessThanEqualOrderByNextRunAtAsc(clock.instant(),PageRequest.of(0,50))
                .stream().map(TelegramSchedule::getAccountId).toList();
    }
    @Transactional
    public void prepare(UUID owner) {
        if(!properties.enabled()) { return; } lock(owner);
        var schedule=schedules.findById(owner).orElse(null);Instant now=clock.instant();
        if(schedule==null || !schedule.isEnabled() || schedule.getNextRunAt().isAfter(now)) { return; }
        var link=links.findById(owner).orElse(null);
        if(link==null || !link.linked()) { schedule.pause();return; }
        var request=schedule.request(); Instant slot=schedule.getNextRunAt();
        // Times inside quiet hours are refused when saving, so this run is late: hold it until they end.
        var quietEnd=times.quietEnd(request,now);
        if(quietEnd.isPresent()) { schedule.advance(quietEnd.get());return; }
        Instant remindAt=request.reminderMinutes()==null?null:now.plus(Duration.ofMinutes(request.reminderMinutes()));
        schedule.advance(times.next(request,now)); // One fresh run; do not burst-send missed slots after an outage.
        // An unanswered review comes back instead of a copy: answering both would move the next review date twice.
        if(request.purpose()==TelegramDtos.Purpose.REVIEW) {
            var repeated=repeatReview(link,request.area(),request.level(),request.questionCount());
            if(repeated.isPresent()) {
                repeated.get().lessons().forEach(lesson->lesson.remind(remindAt));
                int left=request.questionCount()-repeated.get().questions();
                var more=left>0?select(link,request.purpose(),request.area(),request.level(),left):null;
                if(more!=null && !more.questions().isEmpty()) {
                    if(repeated.get().notice().isEmpty()) { queue.say(link,TelegramMessage.text("Các câu ở trên thuộc đề ôn trước: bấm nút hoặc Reply đúng tin để trả lời. Dưới đây là đề ôn mới.")); }
                    send(link,slot,request.purpose(),request.area(),request.level(),more.questions().size(),more,false).remind(remindAt);
                }
                return;
            }
        }
        var selection=select(link,request.purpose(),request.area(),request.level(),request.questionCount());
        if(selection.questions().isEmpty() && selection.onTheWay()) { return; }
        if(!selection.questions().isEmpty()) {
            send(link,slot,request.purpose(),request.area(),request.level(),request.questionCount(),selection,false).remind(remindAt);return;
        }
        String reason=selection.unavailable()?"CONTENT_UNAVAILABLE":request.purpose()==TelegramDtos.Purpose.REVIEW?"NO_MATCHING_DUE_ITEMS":"INSUFFICIENT_NEW_CONTENT";
        String notice=String.join("|",request.purpose().name(),request.area().name(),request.level().name(),reason);
        boolean told=notice.equals(lastScheduledNotice(owner));
        var skipped=new TelegramDelivery(link,slot,now,request.purpose(),json.write(new TelegramDtos.AssignedSet(List.of(),false,notice)));
        skipped.state("SKIPPED",reason);deliveries.saveAndFlush(skipped);
        if(!told) { queue.say(link,TelegramMessage.text(skipped(request.purpose(),reason,request.area(),request.level())+" Bot chỉ báo một lần, đến giờ hẹn mà có bài thì bot vẫn tự gửi.")); }
    }
    public List<UUID> dueReminders() {
        if(!properties.enabled()) { return List.of(); }
        return deliveries.findByRemindAtLessThanEqualOrderByRemindAtAsc(clock.instant(),PageRequest.of(0,50)).stream().map(TelegramDelivery::getAccountId).distinct().toList();
    }
    /** One message for all scheduled lessons whose reminder is due. Clearing remindAt in the same transaction keeps it to one. */
    @Transactional
    public void remind(UUID owner) {
        if(!properties.enabled()) { return; } lock(owner);
        Instant now=clock.instant();
        var due=deliveries.findByAccountIdAndRemindAtLessThanEqualOrderByCreatedAtAsc(owner,now);
        if(due.isEmpty()) { return; }
        var link=links.findById(owner).filter(TelegramLink::linked).orElse(null);
        var request=schedules.findById(owner).filter(TelegramSchedule::isEnabled).map(TelegramSchedule::request).filter(found->found.reminderMinutes()!=null).orElse(null);
        if(link==null || request==null) { due.forEach(lesson->lesson.remind(null));return; }
        var quietEnd=times.quietEnd(request,now);
        if(quietEnd.isPresent()) { due.forEach(lesson->lesson.remind(quietEnd.get()));return; } // Checked again then, so it is never out of date.
        Duration wait=Duration.ofMinutes(request.reminderMinutes());List<TelegramFormat.Reminder> reminders=new ArrayList<>();
        for(var lesson:due) {
            boolean stale=lesson.getRemindAt().isBefore(now.minus(TelegramQueue.OFFLINE_LIMIT));lesson.remind(null);
            var open=assigned(lesson).open();
            if(stale || open.isEmpty() || !lesson.getGeneration().equals(link.getGeneration()) || !answerable(lesson) || questions(lesson).isEmpty()) { continue; }
            var rows=outgoing.findByDeliveryId(lesson.getId());
            var shown=rows.stream().filter(TelegramOutgoing::isShown).map(TelegramOutgoing::getClaimedAt).filter(Objects::nonNull).max(Comparator.naturalOrder());
            // The wait starts when the questions reach the chat, also after an outage or a repeat.
            if(rows.stream().anyMatch(TelegramOutgoing::isWaiting)) { lesson.remind(now.plus(wait)); }
            else if(shown.isEmpty()) { continue; }
            else if(shown.get().plus(wait).isAfter(now)) { lesson.remind(shown.get().plus(wait)); }
            else { reminders.add(new TelegramFormat.Reminder(lesson.getId(),lesson.getPurpose(),lesson.getCreatedAt(),open.size())); }
        }
        if(!reminders.isEmpty()) { queue.say(link,format.reminder(reminders,ZoneId.of(request.timezone()))); }
    }
    /** Every question of this skill needs something the bot cannot send. */
    private String webOnly(StudyArea area,EnglishLevel level) {
        return area==StudyArea.LISTENING || area==StudyArea.PRONUNCIATION?"Phần "+TelegramFormat.label(area)+" hiện chỉ học được trên web, vì bot chưa gửi được bản ghi âm.":"Chưa có câu "+TelegramFormat.topic(area,level)+" nào gửi được qua Telegram.";
    }
    private String skipped(TelegramDtos.Purpose purpose,String reason,StudyArea area,EnglishLevel level) {
        String topic=TelegramFormat.topic(area,level);
        if(purpose==TelegramDtos.Purpose.NEW_LEARNING && reason.equals("CONTENT_UNAVAILABLE")) { return "Lần này không có bài. "+webOnly(area,level)+" Bạn đổi kỹ năng của lịch trên web nhé."; }
        return switch(reason) {
            case "NO_MATCHING_DUE_ITEMS" -> "Lần này không có bài: chưa có mục ôn "+topic+" nào đến hạn. Muốn học ngay thì gõ /hoc.";
            case "CONTENT_UNAVAILABLE" -> "Lần này không có bài: các mục ôn "+topic+" đến hạn chưa có câu gửi được qua Telegram. Bạn ôn trên web nhé.";
            default -> "Lần này không có bài: bạn đã nhận hết câu mới "+topic+". Gõ /on để ôn, hoặc đổi kỹ năng và cấp độ trên web.";
        };
    }
    private String lastScheduledNotice(UUID owner) {
        return deliveries.findByAccountIdOrderByCreatedAtDescIdDesc(owner,PageRequest.of(0,50)).stream().map(this::assigned)
                .filter(set->!set.onDemand()).findFirst().map(TelegramDtos.AssignedSet::notice).orElse(null);
    }

    /** Sends a lesson now, also while the schedule is paused. Returns the reason in plain text when nothing is sent. */
    @Transactional
    public Optional<String> request(UUID owner,TelegramDtos.Purpose purpose,TelegramCommand.Options options) {
        available();lock(owner);
        var link=links.findById(owner).filter(TelegramLink::linked).orElseThrow();
        var profile=accounts.getProfile(owner);
        if(!profile.levelConfigured()) { return Optional.of("Bạn chưa chọn cấp độ. Mở trang Hồ sơ trên web để chọn, rồi gõ lại lệnh."); }
        Instant now=clock.instant();ZoneId zone=zone(owner);
        var today=deliveries.findByAccountIdAndCreatedAtGreaterThanEqualOrderByCreatedAtDescIdDesc(owner,now.atZone(zone).toLocalDate().atStartOfDay(zone).toInstant())
                .stream().filter(row->assigned(row).onDemand()).toList();
        if(!today.isEmpty() && today.get(0).getCreatedAt().isAfter(now.minus(REQUEST_COOLDOWN))) { return Optional.of("Bot vừa gửi một đề. Đợi 10 giây rồi thử lại nhé."); }
        int used=today.stream().mapToInt(row->assigned(row).questions().size()).sum();
        if(used>=REQUESTED_QUESTIONS_PER_DAY) { return Optional.of("Hôm nay bạn đã lấy đủ "+REQUESTED_QUESTIONS_PER_DAY+" câu. Mai học tiếp nhé, lịch gửi bài vẫn chạy bình thường."); }
        if(purpose==TelegramDtos.Purpose.REVIEW) {
            var repeated=repeatReview(link,options.area(),options.level(),1);
            if(repeated.isPresent()) { return repeated.get().notice(); }
        }
        var schedule=schedules.findById(owner).map(TelegramSchedule::request).orElse(null);
        int count=options.count()!=null?options.count():schedule!=null?schedule.questionCount():DEFAULT_COUNT;
        count=Math.min(count,REQUESTED_QUESTIONS_PER_DAY-used);
        StudyArea area=options.area();EnglishLevel level=options.level();
        if(purpose==TelegramDtos.Purpose.NEW_LEARNING) {
            if(area==null) { area=schedule!=null?schedule.area():StudyArea.VOCABULARY; }
            if(level==null) { level=schedule!=null && schedule.area()==area?schedule.level():profile.effectiveLevels().get(area); }
        }
        var selection=select(link,purpose,area,level,count);
        if(selection.questions().isEmpty() && selection.onTheWay()) { 
            var quietEnd=schedule==null?Optional.<Instant>empty():times.quietEnd(schedule,now);
            boolean held=quietEnd.isPresent() && unfinished(link).stream().anyMatch(row->row.getStatus().equals("PREPARED") && !assigned(row).onDemand());
            return Optional.of(held?"Đề ôn theo lịch đang đợi hết giờ yên lặng, bot sẽ gửi lúc "+TelegramFormat.moment(quietEnd.get(),zone)+". Muốn học ngay thì gõ /hoc.":"Đề ôn đang được gửi. Đợi một chút nhé.");
        }
        if(selection.questions().isEmpty()) { return Optional.of(nothing(owner,purpose,area,level,selection.unavailable(),zone)); }
        Instant slot=now.truncatedTo(ChronoUnit.MILLIS);
        // One row per account and moment: stay off whole minutes, which belong to the schedule.
        while(slot.equals(slot.truncatedTo(ChronoUnit.MINUTES)) || deliveries.existsByAccountIdAndScheduledAt(owner,slot)) { slot=slot.plusMillis(1); }
        send(link,slot,purpose,area,level,count,selection,true);
        return Optional.empty();
    }
    private String nothing(UUID owner,TelegramDtos.Purpose purpose,StudyArea area,EnglishLevel level,boolean unavailable,ZoneId zone) {
        if(purpose==TelegramDtos.Purpose.NEW_LEARNING && unavailable) { return webOnly(area,level)+" Thử /hoc ngữ pháp hoặc /hoc từ vựng."; }
        if(purpose==TelegramDtos.Purpose.NEW_LEARNING) { return "Đã hết câu mới "+TelegramFormat.topic(area,level)+". Thử kỹ năng khác, ví dụ /hoc ngữ pháp, hoặc gõ /on để ôn."; }
        if(unavailable) { return "Các mục đến hạn chưa có câu gửi được qua Telegram. Bạn ôn trên web nhé."; }
        if(area!=null || level!=null) { return "Không có mục ôn nào đến hạn đúng lựa chọn này. Gõ /on để ôn mọi kỹ năng."; }
        Instant next=review.summary(owner).nextDueAt();
        return "Chưa có mục ôn nào đến hạn."+(next==null?" Câu làm sai sẽ tự vào đây.":" Mục gần nhất đến hạn lúc "+TelegramFormat.moment(next,zone)+".")+" Gõ /hoc để học bài mới.";
    }
    /** Repeats the unanswered questions of a lesson. Returns the reason when that is not possible now. */
    @Transactional
    public Optional<String> resend(TelegramLink link,TelegramDelivery delivery) { return resend(link,delivery,assigned(delivery).open()); }
    private Optional<String> resend(TelegramLink link,TelegramDelivery delivery,List<Integer> wanted) {
        lock(link.getAccountId());
        var waiting=queue.progress(delivery).waiting();
        var positions=wanted.stream().filter(position->!waiting.contains(position)).toList();
        if(positions.isEmpty()) { return Optional.of("Câu hỏi đang được gửi. Đợi một chút nhé."); }
        if(outgoing.countByAccountIdAndMethodNotAndAvailableAtGreaterThanAndAvailableAtLessThanEqual(link.getAccountId(),TelegramOutgoing.EDIT_BUTTONS,clock.instant().minusSeconds(60),clock.instant())>=MESSAGES_PER_MINUTE) { return Optional.of("Bot vừa gửi nhiều tin. Đợi một phút rồi thử lại nhé."); }
        var questions=questions(delivery);
        if(questions.isEmpty()) { return Optional.of(withdrawn(delivery)); }
        String intro="<b>"+TelegramFormat.label(delivery.getPurpose())+": còn "+assigned(delivery).open().size()+" câu chưa trả lời</b>";
        queue.add(link,delivery.getId(),format.questions(delivery.getId(),intro,questions.get(),positions).stream().map(message->TelegramQueue.Draft.message(message,true)).toList());
        return Optional.empty();
    }
    private record Repeated(int questions,Optional<String> notice,List<TelegramDelivery> lessons) { }
    /**
     * Sends open reviews again, newest first, limited to their questions that are due and match the filter. Empty when there is none.
     * @param count stop after the lesson that reaches this many questions
     */
    private Optional<Repeated> repeatReview(TelegramLink link,StudyArea area,EnglishLevel level,int count) {
        Repeated result=null;List<TelegramDelivery> lessons=new ArrayList<>();
        var due=review.dueItems(link.getAccountId(),area,level,DUE_ITEMS).stream().map(ReviewInboxService.DueItem::id).collect(Collectors.toSet());
        for(var lesson:open(link)) {
            var delivery=lesson.delivery();var set=assigned(delivery);
            if(delivery.getPurpose()!=TelegramDtos.Purpose.REVIEW) { continue; }
            var positions=set.open().stream().filter(position->due.contains(set.questions().get(position-1).reviewItemId())).toList();
            if(positions.isEmpty()) { continue; }
            if(questions(delivery).isEmpty()) { withdrawn(delivery);continue; }
            int before=result==null?0:result.questions();
            if(before>0) { positions=positions.stream().limit(count-before).toList(); }
            var notice=resend(link,delivery,positions);lessons.add(delivery);
            result=new Repeated(before+positions.size(),result==null?notice:result.notice(),lessons);
            if(result.questions()>=count) { break; }
        }
        return Optional.ofNullable(result);
    }
    private List<TelegramDelivery> unfinished(TelegramLink link) {
        return deliveries.findByAccountIdAndGenerationAndStatusInOrderByCreatedAtDescIdDesc(link.getAccountId(),link.getGeneration(),ANSWERABLE,PageRequest.of(0,OPEN_LESSONS));
    }
    public record OpenLesson(TelegramDelivery delivery,Instant shownAt) { }
    /** Unfinished lessons the learner may already see; the one shown last in the chat comes first, also after a repeat. */
    public List<OpenLesson> open(TelegramLink link) {
        var rows=unfinished(link);
        Map<UUID,Instant> shown=new HashMap<>();
        for(var part:outgoing.findByDeliveryIdIn(rows.stream().map(TelegramDelivery::getId).toList())) {
            if(part.isShown()) { shown.merge(part.getDeliveryId(),part.getAvailableAt(),(a,b)->a.isAfter(b)?a:b); }
        }
        return rows.stream().filter(row->shown.containsKey(row.getId())).map(row->new OpenLesson(row,shown.get(row.getId()))).sorted(Comparator.comparing(OpenLesson::shownAt).reversed()).toList();
    }
    public boolean answerable(TelegramDelivery delivery) { return ANSWERABLE.contains(delivery.getStatus()); }
    /** Pinned questions; empty when one of them was withdrawn, because the lesson can no longer be graded. */
    public Optional<List<QuestionBank.ReviewedQuestion>> questions(TelegramDelivery delivery) {
        List<QuestionBank.ReviewedQuestion> result=new ArrayList<>();
        for(var item:assigned(delivery).questions()) {
            var question=bank.find(item.versionId());
            if(question.isEmpty()) { return Optional.empty(); }
            result.add(question.get());
        }
        return Optional.of(result);
    }
    @Transactional
    public String withdrawn(TelegramDelivery delivery) {
        delivery.state("CANCELLED","CONTENT_UNAVAILABLE");queue.stop(delivery);
        return "Đề này có câu đã được gỡ nên không chấm được. Gõ /hoc để lấy đề khác.";
    }
    private record Selection(List<QuestionBank.ReviewedQuestion> questions,List<TelegramDtos.Assigned> assigned,boolean unavailable,boolean onTheWay) { }
    private Selection select(TelegramLink link,TelegramDtos.Purpose purpose,StudyArea area,EnglishLevel level,int count) {
        List<QuestionBank.ReviewedQuestion> questions=new ArrayList<>();List<TelegramDtos.Assigned> assigned=new ArrayList<>();boolean unavailable=false,onTheWay=false;UUID owner=link.getAccountId();
        if(purpose==TelegramDtos.Purpose.REVIEW) {
            // Items of an unanswered lesson are not assigned twice.
            Set<UUID> reserved=new HashSet<>();
            for(var lesson:unfinished(link)) { var set=assigned(lesson);set.open().forEach(position->reserved.add(set.questions().get(position-1).reviewItemId())); }
            for(var item:review.dueItems(owner,area,level,DUE_ITEMS)) {
                if(questions.size()==count) { break; }
                if(reserved.contains(item.id())) { onTheWay=true;continue; }
                var variant=bank.telegramVariant(item.knowledgeKey(),item.area(),item.level(),item.versionId());
                if(variant.isEmpty()) { unavailable=true;continue; }
                questions.add(variant.get());
                assigned.add(new TelegramDtos.Assigned(variant.get().id(),variant.get().knowledgeKey(),item.id(),item.lessonId()));
            }
        } else {
            Map<String,Instant> sent=new HashMap<>();Set<UUID> used=new HashSet<>(deliveries.answeredOnWeb(owner));
            for(var old:deliveries.findByAccountIdAndStatusIn(owner,List.of("PREPARED","SENT","GRADED","UNCERTAIN"))) {
                for(var q:assigned(old).kept()) { used.add(q.versionId());sent.merge(q.knowledgeKey(),old.getCreatedAt(),(a,b)->a.isAfter(b)?a:b); }
            }
            questions.addAll(bank.newQuestions(owner,area,level,count,sent.keySet()));
            if(questions.size()<count) {
                // No new knowledge is left: practise met knowledge with questions the learner has not had.
                for(var q:questions) { used.add(q.id());sent.put(q.knowledgeKey(),clock.instant()); }
                var recent=sent.entrySet().stream().sorted(Map.Entry.comparingByValue()).map(Map.Entry::getKey).toList();
                questions.addAll(bank.furtherQuestions(area,level,count-questions.size(),used,recent));
            }
            for(var q:questions) { assigned.add(new TelegramDtos.Assigned(q.id(),q.knowledgeKey(),null,null)); }
            unavailable=questions.isEmpty() && !bank.telegramReady(area,level);
        }
        return new Selection(questions,assigned,unavailable,onTheWay);
    }
    private TelegramDelivery send(TelegramLink link,Instant slot,TelegramDtos.Purpose purpose,StudyArea area,EnglishLevel level,int requested,Selection selection,boolean onDemand) {
        var questions=selection.questions();
        var delivery=deliveries.saveAndFlush(new TelegramDelivery(link,slot,clock.instant(),purpose,json.write(new TelegramDtos.AssignedSet(selection.assigned(),onDemand,null))));
        boolean oneTopic=questions.stream().allMatch(q->q.area()==questions.get(0).area() && q.level()==questions.get(0).level());
        String intro=format.intro(purpose,oneTopic?questions.get(0).area():null,questions.get(0).level(),questions.size(),requested);
        var positions=new TelegramDtos.AssignedSet(selection.assigned(),onDemand,null).open();
        List<TelegramQueue.Draft> drafts=new ArrayList<>();
        for(int position:positions) {
            var own=format.questions(delivery.getId(),position==1?intro:"",questions,List.of(position));
            own.forEach(message->drafts.add(TelegramQueue.Draft.message(message,false)));
            String audio=questions.get(position-1).definition().prompt().audioUrl();
            if(audio!=null && audio.matches("(?i)^https://[^\\s]+\\.(mp3|m4a)(\\?[^\\s]*)?$")) { drafts.add(TelegramQueue.Draft.audio(audio)); }
        }
        queue.add(link,delivery.getId(),drafts);
        return delivery;
    }
    public TelegramDtos.AssignedSet assigned(TelegramDelivery delivery) { return json.read(delivery.getQuestionsJson(),TelegramDtos.AssignedSet.class); }
    private TelegramDtos.DeliveryView view(TelegramDelivery row) { return new TelegramDtos.DeliveryView(row.getId(),row.getPurpose(),row.getStatus(),row.getReason(),row.getScheduledAt(),row.getCreatedAt(),row.getGradedAt(),row.getResultJson()==null?null:json.read(row.getResultJson(),TelegramDtos.Result.class)); }
    private void lock(UUID owner) { guard.acquire();accounts.lockProfileForLearningWrite(owner); }
    private void available() { if(!properties.enabled()) { throw unavailable(); } }
    static LearningProblem unavailable() { return new LearningProblem(HttpStatus.SERVICE_UNAVAILABLE,"TELEGRAM_UNAVAILABLE","Telegram integration is disabled.",null); }
    private LearningProblem conflict(String code,String detail) { return LearningProblem.conflict(code,detail); }
    static String hash(String token) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8))); }
        catch(NoSuchAlgorithmException impossible) { throw new IllegalStateException("Link digest unavailable."); }
    }
}
