package com.learningenglish.telegram;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;
import com.learningenglish.account.AccountService;
import com.learningenglish.learning.*;
import com.learningenglish.review.*;
import com.learningenglish.shared.error.ResourceNotFoundException;
import com.learningenglish.shared.json.SnapshotJson;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly=true)
public class TelegramService {
    private final TelegramGuardRepository guard;
    private final TelegramLinkRepository links;
    private final TelegramLinkTokenRepository tokens;
    private final TelegramScheduleRepository schedules;
    private final TelegramDeliveryRepository deliveries;
    private final TelegramOutgoingRepository outgoing;
    private final TelegramUpdateReceiptRepository updates;
    private final AccountService accounts;
    private final QuestionBank bank;
    private final QuestionGrader grader;
    private final ReviewInboxService review;
    private final TelegramTimes times;
    private final TelegramFormat format;
    private final TelegramProperties properties;
    private final SnapshotJson json;
    private final Clock clock;
    public TelegramService(TelegramGuardRepository guard,TelegramLinkRepository links,TelegramLinkTokenRepository tokens,
            TelegramScheduleRepository schedules,TelegramDeliveryRepository deliveries,TelegramOutgoingRepository outgoing,
            TelegramUpdateReceiptRepository updates,AccountService accounts,QuestionBank bank,QuestionGrader grader,
            ReviewInboxService review,TelegramTimes times,TelegramFormat format,TelegramProperties properties,SnapshotJson json,Clock clock) {
        this.guard=guard;this.links=links;this.tokens=tokens;this.schedules=schedules;this.deliveries=deliveries;this.outgoing=outgoing;
        this.updates=updates;this.accounts=accounts;this.bank=bank;this.grader=grader;this.review=review;this.times=times;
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
        cancelPending(owner,"SCHEDULE_CHANGED");
        var schedule=schedules.findById(owner).orElseGet(()->new TelegramSchedule(owner));
        schedule.replace(request,next);schedules.save(schedule);
        return settings(owner);
    }
    @Transactional
    public TelegramDtos.Settings pause(UUID owner) {
        lock(owner);schedules.findById(owner).ifPresent(TelegramSchedule::pause);cancelPending(owner,"PAUSED");return settings(owner);
    }
    @Transactional
    public void disconnect(UUID owner) {
        lock(owner);schedules.findById(owner).ifPresent(TelegramSchedule::pause);
        cancelPending(owner,"UNLINKED");tokens.findByAccountIdAndConsumedFalse(owner).forEach(TelegramLinkToken::consume);
        links.findById(owner).ifPresent(TelegramLink::disconnect);
    }
    public TelegramDtos.History history(UUID owner,int page,int size) {
        var rows=deliveries.findByAccountIdOrderByCreatedAtDescIdDesc(owner,PageRequest.of(page,size));
        return new TelegramDtos.History(rows.map(this::view).getContent(),page,size,rows.getTotalElements());
    }
    public TelegramDtos.DeliveryView delivery(UUID owner,UUID id) {
        return view(deliveries.findByIdAndAccountId(id,owner).orElseThrow(()->new ResourceNotFoundException("Telegram delivery not found.")));
    }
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
        schedule.advance(times.next(request,now)); // One fresh run; do not burst-send missed slots after an outage.
        List<QuestionBank.ReviewedQuestion> selected=new ArrayList<>();List<TelegramDtos.Assigned> assigned=new ArrayList<>();
        boolean unavailable=false;
            if(request.purpose()==TelegramDtos.Purpose.REVIEW) {
                for(var item:review.dueItems(owner,request.area(),request.level(),request.questionCount())) {
                    var variant=bank.availableVariant(item.knowledgeKey(),item.area(),item.level(),item.versionId());
                    if(variant.isEmpty()) { unavailable=true;break; }
                    var q=variant.get();selected.add(q);
                    assigned.add(new TelegramDtos.Assigned(q.id(),q.knowledgeKey(),item.id(),item.lessonId()));
                }
            } else {
                Set<String> seen=new HashSet<>();
                for(var old:deliveries.findByAccountIdAndStatusIn(owner,List.of("PREPARED","SENT","GRADED","UNCERTAIN"))) {
                    json.read(old.getQuestionsJson(),TelegramDtos.AssignedSet.class).questions().forEach(q->seen.add(q.knowledgeKey()));
                }
                for(var q:bank.newQuestions(owner,request.area(),request.level(),request.questionCount(),seen)) {
                    selected.add(q);assigned.add(new TelegramDtos.Assigned(q.id(),q.knowledgeKey(),null,null));
                }
            }
        var delivery=deliveries.saveAndFlush(new TelegramDelivery(link,slot,now,request.purpose(),json.write(new TelegramDtos.AssignedSet(assigned))));
        if(selected.size()!=request.questionCount()) {
            delivery.state("SKIPPED",unavailable?"CONTENT_UNAVAILABLE":request.purpose()==TelegramDtos.Purpose.REVIEW?"NO_MATCHING_DUE_ITEMS":"INSUFFICIENT_NEW_CONTENT");return;
        }
        for(String part:format.questions(delivery.getId(),selected)) { enqueue(link,delivery.getId(),"sendMessage",part,false); }
        for(var q:selected) {
            String audio=q.definition().prompt().audioUrl();
            if(audio!=null && audio.matches("(?i)^https://[^\\s]+\\.(mp3|m4a)(\\?[^\\s]*)?$")) {
                enqueue(link,delivery.getId(),"sendAudio",audio,true);
            }
        }
    }
    @Transactional
    public void process(TelegramDtos.Update update) {
        available();guard.acquire();
        if(updates.existsById(update.updateId())) { return; }
        var m=update.message();
        if(m!=null && m.messageId()!=null && m.from()!=null && m.from().id()!=null && m.from().id()>0 && !m.from().bot()
                && m.chat()!=null && m.chat().id()!=null && m.chat().id()>0 && "private".equals(m.chat().type())
                && m.from().id().equals(m.chat().id())) {
            if(m.text()!=null && m.text().matches("^/start(?:@[A-Za-z0-9_]+)? [A-Za-z0-9_-]{43}$")) { connect(m); }
            else { answer(m); }
        }
        updates.save(new TelegramUpdateReceipt(update.updateId(),clock.instant()));
    }
    private void connect(TelegramDtos.Message message) {
        String raw=message.text().substring(message.text().indexOf(' ')+1);
        var token=tokens.findById(hash(raw)).orElse(null);
        if(token==null || token.isConsumed() || !clock.instant().isBefore(token.getExpiresAt())) {
            anonymous(message.chat().id(),"Mã liên kết hết hạn, đã dùng hoặc không hợp lệ. Mở Cài đặt Telegram trên web để lấy mã mới.");return;
        }
        accounts.lockProfileForLearningWrite(token.getAccountId());
        var link=links.findById(token.getAccountId()).orElseThrow();
        var other=links.findByTelegramUserId(message.from().id()).orElse(null);
        if(link.linked() || other!=null) { anonymous(message.chat().id(),"Tài khoản đã liên kết. Ngắt liên kết trên web trước khi đổi tài khoản.");return; }
        String username=message.from().username();
        if(username!=null && !username.matches("[A-Za-z0-9_]{1,64}")) { username=null; }
        link.connect(message.from().id(),message.chat().id(),username,clock.instant());token.consume();
        enqueue(link,null,"sendMessage","Đã liên kết. Mở Cài đặt Telegram trên web để lưu và bật lịch học.",false);
    }
    private void answer(TelegramDtos.Message message) {
        var link=links.findByTelegramUserId(message.from().id()).orElse(null);
        if(link==null || !message.chat().id().equals(link.getChatId())) {
            anonymous(message.chat().id(),"Mở Cài đặt Telegram trên web, bấm Kết nối và Start bằng liên kết mới.");return;
        }
        accounts.lockProfileForLearningWrite(link.getAccountId());
        if(message.replyToMessage()==null || message.replyToMessage().messageId()==null) {
            enqueue(link,null,"sendMessage","Hãy dùng Reply vào đúng tin đề muốn trả lời (kể cả đề cũ).",false);return;
        }
        var sent=outgoing.findByChatIdAndMessageId(link.getChatId(),message.replyToMessage().messageId()).orElse(null);
        if(sent==null || sent.getDeliveryId()==null || !link.getAccountId().equals(sent.getAccountId()) || !link.getGeneration().equals(sent.getGeneration())) {
            enqueue(link,null,"sendMessage","Không tìm thấy đề của tài khoản này. Hãy reply đúng tin đề.",false);return;
        }
        var delivery=deliveries.findById(sent.getDeliveryId()).orElseThrow();
        if(delivery.getResultJson()!=null) { for(String text:format.feedback(json.read(delivery.getResultJson(),TelegramDtos.Result.class))) { enqueue(link,null,"sendMessage",text,false); } return; }
        if(!delivery.getStatus().equals("SENT")) { enqueue(link,null,"sendMessage","Lượt đề chưa gửi hoàn tất. Hãy thử lại sau.",false);return; }
        var assigned=json.read(delivery.getQuestionsJson(),TelegramDtos.AssignedSet.class).questions();
        var selected=assigned.stream().map(q->bank.get(q.versionId())).toList();
        List<com.learningenglish.learning.LearningDtos.Answer> answers;
        List<Boolean> correct=new ArrayList<>();
        try {
            answers=format.parse(message.text(),selected);
            for(int i=0;i<selected.size();i++) { correct.add(Boolean.TRUE.equals(grader.grade(selected.get(i).definition(),answers.get(i)).correct())); }
        } catch(LearningProblem invalid) {
            enqueue(link,null,"sendMessage","Chưa chấm: "+invalid.getMessage()+" Gửi lại toàn bộ đáp án bằng Reply vào đề.",false);return;
        }
        Instant at=clock.instant();List<TelegramDtos.ItemResult> results=new ArrayList<>();
        for(int i=0;i<selected.size();i++) {
            var q=selected.get(i);var ref=assigned.get(i);var feedback=bank.feedback(q.definition());
            UUID event=UUID.nameUUIDFromBytes((delivery.getId()+":"+(i+1)).getBytes(StandardCharsets.UTF_8));
            Instant next=review.recordTelegramResult(link.getAccountId(),ref.reviewItemId(),new MistakeSource(q.knowledgeKey(),q.knowledgeTitle(),q.area(),q.level(),
                    ref.lessonId(),q.id(),event,at,ReviewSource.TELEGRAM,answers.get(i),feedback),correct.get(i));
            results.add(new TelegramDtos.ItemResult(i+1,q.id(),answers.get(i),correct.get(i),feedback,format.solution(q.definition()),next));
        }
        var result=new TelegramDtos.Result(results.size(),(int)correct.stream().filter(Boolean.TRUE::equals).count(),at,List.copyOf(results));
        delivery.grade(json.write(result),at);
        for(String text:format.feedback(result)) { enqueue(link,null,"sendMessage",text,false); }
    }
    public record SendCommand(UUID id,String method,long chatId,String content) {
        @Override public String toString() { return "SendCommand[id="+id+", content=REDACTED]"; }
    }
    @Transactional
    public Optional<SendCommand> claim() {
        if(!properties.enabled()) { return Optional.empty(); }guard.acquire();Instant now=clock.instant();
        for(var stale:outgoing.findByStatusAndClaimedAtLessThan("SENDING",now.minusSeconds(60))) {
            stale.fail("UNCERTAIN","ACKNOWLEDGEMENT_UNKNOWN");refresh(stale.getDeliveryId());
        }
        for(var row:outgoing.findByStatusAndAvailableAtLessThanEqualOrderByAvailableAtAscIdAsc("PENDING",now,PageRequest.of(0,50))) {
            var link=row.getAccountId()==null?null:links.findById(row.getAccountId()).orElse(null);
            if(row.getAccountId()!=null && (link==null || !link.linked() || !link.getGeneration().equals(row.getGeneration()))) {
                row.fail("CANCELLED","UNLINKED");refresh(row.getDeliveryId());continue;
            }
            if(row.getDeliveryId()!=null && !schedules.findById(row.getAccountId()).map(TelegramSchedule::isEnabled).orElse(false)) {
                row.fail("CANCELLED","PAUSED");refresh(row.getDeliveryId());continue;
            }
            row.claim(now);return Optional.of(new SendCommand(row.getId(),row.getMethod(),row.getChatId(),row.getContent()));
        }
        return Optional.empty();
    }
    @Transactional
    public void acknowledge(UUID id,Long messageId,TelegramGateway.SendFailure failure) {
        guard.acquire();var row=outgoing.findById(id).orElseThrow();
        if(!row.getStatus().equals("SENDING")) { return; }
        if(failure==null) { row.sent(messageId); }
        else if(failure.retryAfter()!=null && row.getAttempts()<5) { row.retry(clock.instant().plusSeconds(failure.retryAfter())); }
        else { row.fail(failure.uncertain()?"UNCERTAIN":"FAILED",failure.reason()); }
        refresh(row.getDeliveryId());
    }
    private void refresh(UUID id) {
        if(id==null) { return; }var delivery=deliveries.findById(id).orElseThrow();
        var all=outgoing.findByDeliveryId(id);
        var required=all.stream().filter(row->!row.isOptional()).toList();
        if(required.stream().allMatch(row->row.getStatus().equals("SENT"))) {
            delivery.state("SENT",all.stream().anyMatch(row->row.isOptional()&&Set.of("FAILED","UNCERTAIN").contains(row.getStatus()))?"AUDIO_UNAVAILABLE":null);
        } else {
            String terminal=required.stream().anyMatch(row->row.getStatus().equals("UNCERTAIN"))?"UNCERTAIN":
                    required.stream().anyMatch(row->row.getStatus().equals("FAILED"))?"FAILED":
                    required.stream().anyMatch(row->row.getStatus().equals("CANCELLED"))?"CANCELLED":null;
            if(terminal!=null) {
                delivery.state(terminal,terminal.equals("UNCERTAIN")?"ACKNOWLEDGEMENT_UNKNOWN":terminal.equals("FAILED")?"PROVIDER_REJECTED":"PAUSED_OR_UNLINKED");
                all.stream().filter(row->row.getStatus().equals("PENDING")).forEach(row->row.fail("CANCELLED","DELIVERY_STOPPED"));
            }
        }
    }
    private void cancelPending(UUID owner,String reason) {
        for(var row:outgoing.findByAccountIdAndStatus(owner,"PENDING")) {
            if(row.getDeliveryId()!=null) { row.fail("CANCELLED",reason);refresh(row.getDeliveryId()); }
        }
    }
    private void enqueue(TelegramLink link,UUID delivery,String method,String content,boolean optional) {
        outgoing.save(new TelegramOutgoing(link.getAccountId(),link.getGeneration(),delivery,link.getChatId(),method,content,optional,clock.instant()));
    }
    private void anonymous(long chat,String text) { outgoing.save(new TelegramOutgoing(null,null,null,chat,"sendMessage",text,false,clock.instant())); }
    private TelegramDtos.DeliveryView view(TelegramDelivery row) { return new TelegramDtos.DeliveryView(row.getId(),row.getPurpose(),row.getStatus(),row.getReason(),row.getScheduledAt(),row.getCreatedAt(),row.getGradedAt(),row.getResultJson()==null?null:json.read(row.getResultJson(),TelegramDtos.Result.class)); }
    private void lock(UUID owner) { guard.acquire();accounts.lockProfileForLearningWrite(owner); }
    private void available() { if(!properties.enabled()) { throw new LearningProblem(HttpStatus.SERVICE_UNAVAILABLE,"TELEGRAM_UNAVAILABLE","Telegram integration is disabled.",null); } }
    private LearningProblem conflict(String code,String detail) { return LearningProblem.conflict(code,detail); }
    static String hash(String token) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8))); }
        catch(NoSuchAlgorithmException impossible) { throw new IllegalStateException("Link digest unavailable."); }
    }
}
