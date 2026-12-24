package com.learningenglish.telegram;

import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import com.learningenglish.shared.json.SnapshotJson;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Durable outgoing messages. The worker claims a row, sends it outside any transaction, then acknowledges it. */
@Service
@Transactional
public class TelegramQueue {
    /** Unsent messages are given up after this long without a connection, before the next daily lesson. */
    static final Duration OFFLINE_LIMIT=Duration.ofHours(12);
    private static final Duration FIRST_WAIT=Duration.ofMinutes(1),LONGEST_WAIT=Duration.ofMinutes(5);
    private final TelegramGuardRepository guard;
    private final TelegramLinkRepository links;
    private final TelegramScheduleRepository schedules;
    private final TelegramDeliveryRepository deliveries;
    private final TelegramOutgoingRepository outgoing;
    private final TelegramTimes times;
    private final TelegramFormat format;
    private final TelegramProperties properties;
    private final SnapshotJson json;
    private final Clock clock;
    public TelegramQueue(TelegramGuardRepository guard,TelegramLinkRepository links,TelegramScheduleRepository schedules,TelegramDeliveryRepository deliveries,
            TelegramOutgoingRepository outgoing,TelegramTimes times,TelegramFormat format,TelegramProperties properties,SnapshotJson json,Clock clock) {
        this.guard=guard;this.links=links;this.schedules=schedules;this.deliveries=deliveries;this.outgoing=outgoing;this.times=times;this.format=format;this.properties=properties;this.json=json;this.clock=clock;
    }
    /** @param optional a failure must not change the delivery status */
    public record Draft(String method,String content,boolean optional) {
        static Draft message(TelegramMessage message,boolean optional) { return new Draft("sendMessage",message.stored(),optional); }
        static Draft edit(long message,List<List<TelegramMessage.Button>> buttons) { return new Draft(TelegramOutgoing.EDIT_BUTTONS,TelegramMessage.edit(message,buttons),true); }
        static Draft audio(String url) { return new Draft("sendAudio",url,true); }
        @Override public String toString() { return "Draft[method="+method+", content=REDACTED]"; }
    }
    public record SendCommand(UUID id,String method,long chatId,String content) {
        @Override public String toString() { return "SendCommand[id="+id+", content=REDACTED]"; }
    }
    public void say(TelegramLink link,TelegramMessage message) { say(link,List.of(message)); }
    public void say(TelegramLink link,List<TelegramMessage> messages) { add(link,null,messages.stream().map(message->Draft.message(message,false)).toList()); }
    /** Rows are claimed by time, so each gets its own microsecond to keep the reading order. */
    public void add(TelegramLink link,UUID delivery,List<Draft> drafts) {
        Instant now=clock.instant().truncatedTo(ChronoUnit.MICROS),first=now.minus(drafts.size()-1L,ChronoUnit.MICROS);
        // Messages queued within the same microseconds move ahead, so two batches never mix.
        var earlier=outgoing.findByChatIdAndStatusOrderByAvailableAtAscIdAsc(link.getChatId(),"PENDING").stream().filter(row->!row.getAvailableAt().isAfter(now)).toList();
        for(int i=earlier.size()-1;i>=0 && !earlier.get(i).getAvailableAt().isBefore(first);i--) { first=first.minus(1,ChronoUnit.MICROS);earlier.get(i).postpone(first); }
        for(int i=0;i<drafts.size();i++) {
            var draft=drafts.get(i);
            outgoing.save(new TelegramOutgoing(link.getAccountId(),link.getGeneration(),delivery,link.getChatId(),draft.method(),draft.content(),draft.optional(),
                    now.minus(drafts.size()-1L-i,ChronoUnit.MICROS)));
        }
    }
    public void sayUnlinked(long chat,String text) { outgoing.save(new TelegramOutgoing(null,null,null,chat,"sendMessage",TelegramMessage.text(text).stored(),false,clock.instant())); }

    public Optional<SendCommand> claim() {
        if(!properties.enabled()) { return Optional.empty(); }guard.acquire();Instant now=clock.instant();
        for(var stale:outgoing.findByStatusAndClaimedAtLessThan("SENDING",now.minusSeconds(60))) {
            stale.fail("UNCERTAIN","ACKNOWLEDGEMENT_UNKNOWN");refresh(stale.getDeliveryId());
        }
        for(var row:outgoing.findByStatusAndAvailableAtLessThanEqualOrderByAvailableAtAscIdAsc("PENDING",now,PageRequest.of(0,50))) {
            // Cancelled or postponed with an earlier row of the same delivery.
            if(!row.getStatus().equals("PENDING") || row.getAvailableAt().isAfter(now)) { continue; }
            var link=row.getAccountId()==null?null:links.findById(row.getAccountId()).orElse(null);
            if(row.getAccountId()!=null && (link==null || !link.linked() || !link.getGeneration().equals(row.getGeneration()))) {
                row.fail("CANCELLED","UNLINKED");refresh(row.getDeliveryId());continue;
            }
            if(followsSchedule(row)) {
                var schedule=schedules.findById(row.getAccountId()).filter(TelegramSchedule::isEnabled).orElse(null);
                if(schedule==null) { row.fail("CANCELLED","PAUSED");refresh(row.getDeliveryId());continue; }
                var quietEnd=times.quietEnd(schedule.request(),now);
                if(quietEnd.isPresent()) { holdLessons(row.getChatId(),quietEnd.get());continue; }
            }
            if(outdatedReminder(row,now)) { continue; }
            row.claim(now);return Optional.of(new SendCommand(row.getId(),row.getMethod(),row.getChatId(),row.getContent()));
        }
        return Optional.empty();
    }
    /** A reminder may have waited for the connection. When it no longer fits, or a lesson sent again has a newer one planned, its lessons are checked again from the start. */
    private boolean outdatedReminder(TelegramOutgoing row,Instant now) {
        var reminded=row.getDeliveryId()==null && row.getAccountId()!=null && row.getMethod().equals("sendMessage")?TelegramMessage.reminded(row.getContent()):Map.<UUID,Integer>of();
        if(reminded.isEmpty()) { return false; }
        var request=schedules.findById(row.getAccountId()).filter(TelegramSchedule::isEnabled).map(TelegramSchedule::request).filter(found->found.reminderMinutes()!=null).orElse(null);
        var lessons=deliveries.findAllById(reminded.keySet());
        if(request!=null && times.quietEnd(request,now).isEmpty() && lessons.stream().allMatch(lesson->TelegramService.ANSWERABLE.contains(lesson.getStatus()) && lesson.getRemindAt()==null && assigned(lesson).open().size()==reminded.get(lesson.getId()))) { return false; }
        row.fail("CANCELLED","REMINDER_OUTDATED");lessons.forEach(lesson->lesson.remind(now));return true;
    }
    /** A lesson delayed into the quiet hours waits until they end; replies to the learner are not held. */
    private void holdLessons(long chat,Instant until) {
        Instant at=until;
        for(var row:outgoing.findByChatIdAndStatusOrderByAvailableAtAscIdAsc(chat,"PENDING")) { if(followsSchedule(row)) { row.hold(at);at=at.plus(1,ChronoUnit.MICROS); } }
    }
    public void acknowledge(UUID id,Long messageId,TelegramGateway.SendFailure failure) {
        guard.acquire();var row=outgoing.findById(id).orElseThrow();
        if(!row.getStatus().equals("SENDING")) { return; }
        if(row.isEdit()) { // Only decoration: tried once, so it never holds back a question or a result.
            if(failure==null) { row.sent(null);connected(); } else { row.fail(failure.uncertain()?"UNCERTAIN":"FAILED",failure.reason()); }
            return;
        }
        if(failure==null) { row.sent(messageId);connected(); }
        else if(failure.reason().equals(TelegramOutgoing.UNREACHABLE)) { offline(row);return; }
        else if(failure.retryAfter()!=null && row.getAttempts()<5) {
            Instant at=clock.instant().truncatedTo(ChronoUnit.MICROS).plusSeconds(failure.retryAfter());row.retry(at);
            // Later messages of this chat wait too, otherwise they would overtake the delayed one.
            for(var later:outgoing.findByChatIdAndStatusOrderByAvailableAtAscIdAsc(row.getChatId(),"PENDING")) {
                if(!later.getId().equals(id)) { at=at.plus(1,ChronoUnit.MICROS);later.postpone(at); }
            }
        }
        else { row.fail(failure.uncertain()?"UNCERTAIN":"FAILED",failure.reason()); }
        refresh(row.getDeliveryId());
    }
    /** Nothing left this machine: try again later, and give up by age instead of by number of tries. */
    private void offline(TelegramOutgoing row) {
        Instant now=clock.instant().truncatedTo(ChronoUnit.MICROS),since=row.waitingSince()==null?now:row.waitingSince();
        row.unreachable(since);
        var waiting=outgoing.findByChatIdAndStatusOrderByAvailableAtAscIdAsc(row.getChatId(),"PENDING").stream().filter(other->!other.getId().equals(row.getId())).toList();
        if(!now.isBefore(since.plus(OFFLINE_LIMIT))) {
            Set<UUID> stopped=new LinkedHashSet<>();
            for(var old:java.util.stream.Stream.concat(java.util.stream.Stream.of(row),waiting.stream()).toList()) {
                if(old.waitingSince()!=null && !now.isBefore(old.waitingSince().plus(OFFLINE_LIMIT))) { old.fail("FAILED",TelegramOutgoing.UNREACHABLE);if(old.getDeliveryId()!=null) { stopped.add(old.getDeliveryId()); } }
            }
            stopped.forEach(this::refresh);return;
        }
        Duration waited=Duration.between(since,now);
        Instant at=now.plus(waited.compareTo(FIRST_WAIT)<0?FIRST_WAIT:waited.compareTo(LONGEST_WAIT)>0?LONGEST_WAIT:waited);
        row.postpone(at);
        for(var later:waiting) { at=at.plus(1,ChronoUnit.MICROS);later.waitFrom(now);later.postpone(at); }
    }
    /** A message got through, so everything that waits for the connection can go now, in its old order. */
    private void connected() {
        var rows=outgoing.findByStatusAndReasonStartingWithOrderByAvailableAtAscIdAsc("PENDING",TelegramOutgoing.UNREACHABLE);
        Instant now=clock.instant().truncatedTo(ChronoUnit.MICROS);
        for(int i=0;i<rows.size();i++) { rows.get(i).postpone(now.minus(rows.size()-1L-i,ChronoUnit.MICROS)); }
    }
    /** Pausing or editing the schedule keeps lessons the learner asked for; unlinking stops everything. */
    public void cancelPending(UUID owner,String reason) {
        for(var row:outgoing.findByAccountIdAndStatus(owner,"PENDING")) {
            if(row.getStatus().equals("PENDING") && row.getDeliveryId()!=null && (reason.equals("UNLINKED") || followsSchedule(row))) { row.fail("CANCELLED",reason);refresh(row.getDeliveryId()); }
        }
    }
    /** A scheduled lesson of which nothing was sent yet; once a question is out, the rest belongs to the learner. */
    private boolean followsSchedule(TelegramOutgoing row) {
        if(row.getDeliveryId()==null) { return false; }
        var delivery=deliveries.findById(row.getDeliveryId()).orElseThrow();
        return delivery.getStatus().equals("PREPARED") && !assigned(delivery).onDemand()
                && outgoing.findByDeliveryId(delivery.getId()).stream().noneMatch(part->part.isShown() || part.getStatus().equals("SENDING"));
    }
    private TelegramDtos.AssignedSet assigned(TelegramDelivery delivery) { return json.read(delivery.getQuestionsJson(),TelegramDtos.AssignedSet.class); }
    /** Which questions of a lesson reached the chat and which are still on their way. */
    public record Progress(Set<Integer> shown,Set<Integer> waiting) {
        /** Unanswered questions that will not arrive by themselves. */
        public List<Integer> lost(TelegramDtos.AssignedSet set) { return set.open().stream().filter(position->!shown.contains(position) && !waiting.contains(position)).toList(); }
    }
    public Progress progress(TelegramDelivery delivery) {
        Set<Integer> shown=new HashSet<>(),waiting=new HashSet<>(),broken=new HashSet<>();
        for(var row:outgoing.findByDeliveryId(delivery.getId()).stream().sorted(Comparator.comparing(TelegramOutgoing::getAvailableAt)).toList()) {
            if(!row.getMethod().equals("sendMessage")) { continue; }
            Integer position=TelegramMessage.position(row.getContent());
            // Older versions put the whole lesson into messages without a question number.
            var positions=position!=null?Set.of(position):java.util.stream.IntStream.rangeClosed(1,assigned(delivery).questions().size()).boxed().collect(java.util.stream.Collectors.toSet());
            if(row.isWaiting()) { waiting.addAll(positions); }
            // A long question counts only when all its parts arrived: the last one has the buttons.
            if(!row.isShown()) { broken.addAll(positions); }
            if(!TelegramMessage.continued(row.getContent())) { positions.stream().filter(value->!broken.contains(value)).forEach(shown::add);broken.removeAll(positions); }
        }
        return new Progress(shown,waiting);
    }
    /** Drops messages of a finished or withdrawn lesson that were not sent yet. */
    public void stop(TelegramDelivery delivery) {
        outgoing.findByDeliveryId(delivery.getId()).stream().filter(row->row.getStatus().equals("PENDING")).forEach(row->row.fail("CANCELLED","DELIVERY_STOPPED"));
    }
    private void refresh(UUID id) {
        if(id==null) { return; }var delivery=deliveries.findById(id).orElseThrow();
        var all=outgoing.findByDeliveryId(id);
        if(all.stream().anyMatch(row->"DELIVERY_STOPPED".equals(row.getReason()))) { return; } // Already graded or withdrawn.
        var required=all.stream().filter(row->!row.isOptional()).toList();
        if(required.stream().anyMatch(row->"UNLINKED".equals(row.getReason()))) { delivery.state("CANCELLED","PAUSED_OR_UNLINKED");return; }
        boolean waiting=required.stream().anyMatch(TelegramOutgoing::isWaiting),shown=all.stream().anyMatch(row->row.isShown() && row.getMethod().equals("sendMessage"));
        var lost=progress(delivery).lost(assigned(delivery));
        // Each question is its own message: what arrived stays answerable whatever happens to the others.
        if(has(required,"UNCERTAIN")) { delivery.state("UNCERTAIN","ACKNOWLEDGEMENT_UNKNOWN"); }
        else if(waiting) { return; }
        else if(shown) {
            boolean audioLost=all.stream().anyMatch(row->row.getMethod().equals("sendAudio")&&Set.of("FAILED","UNCERTAIN").contains(row.getStatus()));
            delivery.state("SENT",!lost.isEmpty()?"PARTLY_SENT":audioLost?"AUDIO_UNAVAILABLE":null);
        }
        else if(has(required,"FAILED")) { delivery.state("FAILED",required.stream().anyMatch(row->TelegramOutgoing.UNREACHABLE.equals(row.getReason()))?TelegramOutgoing.UNREACHABLE:"PROVIDER_REJECTED"); }
        else { delivery.state("CANCELLED","PAUSED_OR_UNLINKED"); }
        if(all.stream().noneMatch(TelegramOutgoing::isWaiting) && has(all,"FAILED")) { report(delivery,shown,lost,all); }
    }
    /** All parts are settled and some did not arrive. */
    private void report(TelegramDelivery delivery,boolean shown,List<Integer> lost,List<TelegramOutgoing> rows) {
        var link=links.findById(delivery.getAccountId()).filter(TelegramLink::linked).filter(found->found.getGeneration().equals(delivery.getGeneration())).orElse(null);
        if(link==null || delivery.getResultJson()!=null || rows.stream().anyMatch(row->Set.of("BOT_BLOCKED","BOT_CREDENTIALS_INVALID").contains(String.valueOf(row.getReason())))) { return; }
        var set=assigned(delivery);
        if(!shown) { say(link,TelegramMessage.text("Có một đề không gửi được. Gõ "+(delivery.getPurpose()==TelegramDtos.Purpose.REVIEW?"/on để ôn lại.":"/hoc để lấy đề mới."))); }
        else if(!lost.isEmpty()) { say(link,format.partlySent(delivery.getId(),lost,!set.answers().isEmpty() && lost.containsAll(set.open()))); }
    }
    private boolean has(List<TelegramOutgoing> rows,String status) { return rows.stream().anyMatch(row->row.getStatus().equals(status)); }
}
