package com.learningenglish.telegram;

import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import com.learningenglish.account.AccountService;
import com.learningenglish.dictionary.*;
import com.learningenglish.learning.*;
import com.learningenglish.learning.LearningDtos.Answer;
import com.learningenglish.review.*;
import com.learningenglish.shared.json.SnapshotJson;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Webhook updates from Telegram: linking, commands, typed answers and tapped buttons, each handled once. */
@Service
@Transactional
public class TelegramUpdateService {
    private static final String NOT_LINKED="Tài khoản Telegram này chưa liên kết. Mở trang Telegram trên web, bấm Kết nối Telegram rồi bấm Start bằng liên kết mới.";
    /** Plain text counts for a lesson shown within this time; older ones need a reply or /de first. */
    private static final Duration PLAIN_ANSWER=Duration.ofHours(24);
    private final TelegramGuardRepository guard;
    private final TelegramLinkRepository links;
    private final TelegramLinkTokenRepository tokens;
    private final TelegramDeliveryRepository deliveries;
    private final TelegramOutgoingRepository outgoing;
    private final TelegramUpdateReceiptRepository updates;
    private final TelegramService telegram;
    private final TelegramQueue queue;
    private final AccountService accounts;
    private final QuestionBank bank;
    private final QuestionGrader grader;
    private final ReviewInboxService review;
    private final TelegramAnswers answers;
    private final TelegramFormat format;
    private final TelegramProperties properties;
    private final SnapshotJson json;
    private final Clock clock;
    private final DictionaryService dictionary;
    public TelegramUpdateService(TelegramGuardRepository guard,TelegramLinkRepository links,TelegramLinkTokenRepository tokens,TelegramDeliveryRepository deliveries,
            TelegramOutgoingRepository outgoing,TelegramUpdateReceiptRepository updates,TelegramService telegram,TelegramQueue queue,AccountService accounts,
            QuestionBank bank,QuestionGrader grader,ReviewInboxService review,TelegramAnswers answers,TelegramFormat format,TelegramProperties properties,SnapshotJson json,Clock clock,DictionaryService dictionary) {
        this.guard=guard;this.links=links;this.tokens=tokens;this.deliveries=deliveries;this.outgoing=outgoing;this.updates=updates;this.telegram=telegram;
        this.queue=queue;this.accounts=accounts;this.bank=bank;this.grader=grader;this.review=review;this.answers=answers;this.format=format;
        this.properties=properties;this.json=json;this.clock=clock;this.dictionary=dictionary;
    }
    /** The returned value is the webhook response body. */
    public TelegramDtos.WebhookAck process(TelegramDtos.Update update) {
        if(!properties.enabled()) { throw TelegramService.unavailable(); }
        guard.acquire();
        var tap=update.callbackQuery();var message=update.message();
        if(updates.existsById(update.updateId())) { return tap==null || tap.id()==null?TelegramDtos.WebhookAck.RECEIVED:TelegramDtos.WebhookAck.answer(tap.id(),null); }
        var response=TelegramDtos.WebhookAck.RECEIVED;
        if(tap!=null) {
            if(tap.id()!=null && tap.message()!=null && privateHuman(tap.from(),tap.message().chat())) { response=TelegramDtos.WebhookAck.answer(tap.id(),tapped(tap)); }
        } else if(message!=null && message.messageId()!=null && privateHuman(message.from(),message.chat())) { received(message); }
        updates.save(new TelegramUpdateReceipt(update.updateId(),clock.instant()));
        return response;
    }
    private boolean privateHuman(TelegramDtos.Sender from,TelegramDtos.Chat chat) {
        return from!=null && from.id()!=null && from.id()>0 && !from.bot() && chat!=null && chat.id()!=null && chat.id()>0
                && "private".equals(chat.type()) && from.id().equals(chat.id());
    }
    /** The linked account of a private chat, with its owner lock held. */
    private Optional<TelegramLink> linked(TelegramDtos.Sender from,TelegramDtos.Chat chat) {
        var link=links.findByTelegramUserId(from.id()).filter(found->chat.id().equals(found.getChatId()));
        link.ifPresent(found->accounts.lockProfileForLearningWrite(found.getAccountId()));
        return link;
    }
    private void received(TelegramDtos.Message message) {
        if(message.text()!=null && message.text().matches("^/start(?:@[A-Za-z0-9_]+)? [A-Za-z0-9_-]{43}$")) { connect(message);return; }
        var link=linked(message.from(),message.chat()).orElse(null);
        if(link==null) { queue.sayUnlinked(message.chat().id(),NOT_LINKED);return; }
        var command=TelegramCommand.parse(message.text());
        if(command.isPresent()) { run(link,command.get()); } else { answer(link,message); }
    }
    private void connect(TelegramDtos.Message message) {
        String raw=message.text().substring(message.text().indexOf(' ')+1);long chat=message.chat().id();
        var token=tokens.findById(TelegramService.hash(raw)).orElse(null);
        if(token==null || token.isConsumed() || !clock.instant().isBefore(token.getExpiresAt())) {
            queue.sayUnlinked(chat,"Mã liên kết đã hết hạn, đã dùng hoặc không đúng. Mở trang Telegram trên web để lấy mã mới.");return;
        }
        accounts.lockProfileForLearningWrite(token.getAccountId());
        var link=links.findById(token.getAccountId()).orElseThrow();
        if(link.linked() || links.findByTelegramUserId(message.from().id()).isPresent()) { queue.sayUnlinked(chat,"Tài khoản đã được liên kết. Hãy ngắt liên kết trên web trước khi đổi tài khoản.");return; }
        String username=message.from().username();
        if(username!=null && !username.matches("[A-Za-z0-9_]{1,64}")) { username=null; }
        link.connect(message.from().id(),chat,username,clock.instant());token.consume();
        queue.say(link,format.help("Đã liên kết. Gõ /hoc để làm đề đầu tiên, hoặc đặt lịch gửi bài trong trang Telegram trên web."));
    }
    private void run(TelegramLink link,TelegramCommand command) {
        UUID owner=link.getAccountId();
        switch(command.name()) {
            case HOC -> request(link,TelegramDtos.Purpose.NEW_LEARNING,command);
            case ON -> request(link,TelegramDtos.Purpose.REVIEW,command);
            case DE -> telegram.open(link).stream().findFirst().map(lesson->telegram.resend(link,lesson.delivery()))
                    .orElse(Optional.of("Không còn câu nào chờ trả lời. Gõ /hoc để lấy đề mới.")).ifPresent(notice->tell(link,notice));
            case THONGKE -> queue.say(link,format.statistics(telegram.statistics(owner),review.summary(owner).dueItems()));
            case LICH -> showSchedule(link,telegram.settings(owner));
            case TAMDUNG -> {
                var schedule=telegram.settings(owner).schedule();
                if(schedule==null) { showSchedule(link,telegram.settings(owner)); }
                else if(!schedule.enabled()) { tell(link,"Lịch đang tạm dừng sẵn rồi. Gõ /tieptuc để bật lại."); }
                else { telegram.pause(owner);tell(link,"Đã tạm dừng lịch. Bạn vẫn dùng được /hoc và /on. Gõ /tieptuc để bật lại."); }
            }
            case TIEPTUC -> showSchedule(link,telegram.resume(owner));
            case DICT -> lookUp(link,command.argument());
            case START, HELP -> queue.say(link,format.help(""));
            case UNKNOWN -> tell(link,"Bot không có lệnh này. Gõ /help để xem các lệnh.");
        }
    }
    private void lookUp(TelegramLink link,String word) {
        if(word.isBlank() || word.length()>100) { tell(link,"Gõ từ cần tra sau lệnh, ví dụ: /dict bar");return; }
        queue.say(link,format.matches(dictionary.search(word,DictionaryDtos.Kind.ALL,DictionaryService.MAX_RESULTS),word.strip()));
    }
    private void showSchedule(TelegramLink link,TelegramDtos.Settings settings) {
        if(settings.schedule()==null) { tell(link,"Bạn chưa đặt lịch. Đặt lịch trong trang Telegram trên web, hoặc gõ /hoc để học ngay."); }
        else { queue.say(link,format.schedule(settings.schedule())); }
    }
    private void request(TelegramLink link,TelegramDtos.Purpose purpose,TelegramCommand command) {
        var options=command.options();
        if(options.isEmpty()) { tell(link,"Bot chưa hiểu lựa chọn này. Kỹ năng: từ vựng, ngữ pháp, phát âm, đọc, nghe. Cấp độ: B1 đến C2. Số câu: 1 đến 10. Ví dụ: /hoc ngữ pháp C1 3");return; }
        telegram.request(link.getAccountId(),purpose,options.get()).ifPresent(notice->tell(link,notice));
    }
    private void tell(TelegramLink link,String text) { queue.say(link,TelegramMessage.text(text)); }

    private void answer(TelegramLink link,TelegramDtos.Message message) {
        TelegramOutgoing replied=null;
        if(message.replyToMessage()!=null && message.replyToMessage().messageId()!=null) {
            replied=outgoing.findByChatIdAndMessageId(link.getChatId(),message.replyToMessage().messageId()).orElse(null);
            if(replied==null || !link.getAccountId().equals(replied.getAccountId()) || !link.getGeneration().equals(replied.getGeneration())) {
                tell(link,"Không tìm thấy đề của tin này. Gõ /de để xem lại câu chưa trả lời, hoặc /hoc để lấy đề mới.");return;
            }
        }
        // A reply to a notice or a result is treated like a plain message.
        boolean lesson=replied!=null && replied.getDeliveryId()!=null;
        var latest=lesson?null:telegram.open(link).stream().findFirst().orElse(null);
        var delivery=lesson?deliveries.findById(replied.getDeliveryId()).orElseThrow():latest==null?null:latest.delivery();
        if(delivery==null) { tell(link,"Không có câu nào chờ trả lời. Gõ /hoc để lấy đề mới hoặc /help để xem hướng dẫn.");return; }
        if(!lesson && !latest.shownAt().isAfter(clock.instant().minus(PLAIN_ANSWER))) {
            tell(link,"Đề chưa xong gần nhất đã gửi hơn 24 giờ trước, nên bot chưa tính tin này là đáp án. Reply đúng tin câu hỏi, hoặc gõ /de để nhận lại câu hỏi.");return;
        }
        if(delivery.getResultJson()!=null) { queue.say(link,feedback(link,delivery,json.read(delivery.getResultJson(),TelegramDtos.Result.class)));return; }
        if(!telegram.answerable(delivery)) { tell(link,"Lượt này đã dừng nên không chấm được. Gõ /hoc để lấy đề mới.");return; }
        var questions=telegram.questions(delivery).orElse(null);
        if(questions==null) { tell(link,telegram.withdrawn(delivery));return; }
        var open=telegram.assigned(delivery).open();
        if(!lesson) {
            Integer only=open.size()==1?open.get(0):null;
            var chatter=TelegramChatter.hint(message.text(),only!=null && questions.get(only-1).definition().type()==QuestionType.TEXT_INPUT);
            if(chatter.isPresent()) { tell(link,chatter.get()+" Nếu đây là đáp án thật, Reply tin câu hỏi hoặc thêm số câu ở trước, ví dụ "+open.get(0)+"=đáp án.");return; }
        }
        Map<Integer,Answer> given;
        try { given=answers.parse(message.text(),questions,lesson && replied.getMethod().equals("sendMessage")?TelegramMessage.position(replied.getContent()):null,open); }
        catch(LearningProblem invalid) {
            tell(link,"Chưa ghi nhận. "+invalid.getMessage()+(questions.size()>1?" Câu chưa trả lời: "+TelegramFormat.numbers(open)+".":"")+" Gõ /de để xem lại câu hỏi.");return;
        }
        var result=record(link,delivery,questions,given,null);
        if(result.isEmpty()) { tell(link,"Đã ghi câu "+TelegramFormat.numbers(given.keySet())+". Còn câu "+TelegramFormat.numbers(telegram.assigned(delivery).open())+"."); }
    }
    /** Returns the short text shown over the chat after a tap. */
    private String tapped(TelegramDtos.CallbackQuery tap) {
        var link=linked(tap.from(),tap.message().chat()).orElse(null);
        if(link==null) { return "Tài khoản Telegram này chưa liên kết. Mở trang Telegram trên web để kết nối."; }
        String data=tap.data()==null?"":tap.data();
        if(data.equals(TelegramFormat.MORE_NEW) || data.equals(TelegramFormat.MORE_REVIEW)) {
            var purpose=data.equals(TelegramFormat.MORE_NEW)?TelegramDtos.Purpose.NEW_LEARNING:TelegramDtos.Purpose.REVIEW;
            var notice=telegram.request(link.getAccountId(),purpose,TelegramCommand.Options.NONE);
            notice.ifPresent(text->tell(link,text));
            return notice.isPresent()?null:"Bot đang gửi bài.";
        }
        var word=TelegramFormat.WORD.matcher(data);
        if(word.matches()) {
            var entry=dictionary.find(TelegramFormat.longId(word.group(1)));
            if(entry.isEmpty()) { return "Từ này không còn trong từ điển. Gõ /dict để tra lại."; }
            queue.say(link,format.entry(entry.get()));return null;
        }
        var choice=TelegramFormat.CHOICE.matcher(data);var partial=TelegramFormat.PARTIAL.matcher(data);
        String id=choice.matches()?choice.group(1):partial.matches()?partial.group(2):null;
        var delivery=id==null?null:deliveries.findByIdAndAccountId(TelegramFormat.longId(id),link.getAccountId()).filter(found->found.getGeneration().equals(link.getGeneration())).orElse(null);
        if(delivery==null) { return "Không tìm thấy đề này. Gõ /hoc để lấy đề mới."; }
        if(delivery.getResultJson()!=null) { return "Đề này đã chấm: "+score(json.read(delivery.getResultJson(),TelegramDtos.Result.class))+"."; }
        if(!telegram.answerable(delivery)) { return "Lượt này đã dừng nên không chấm được. Gõ /hoc để lấy đề mới."; }
        var questions=telegram.questions(delivery).orElse(null);
        if(questions==null) { return telegram.withdrawn(delivery); }
        if(!choice.matches()) {
            if(partial.group(1).equals("d")) { return telegram.resend(link,delivery).orElse("Bot đang gửi lại."); }
            if(telegram.assigned(delivery).answers().isEmpty()) { return "Bạn chưa trả lời câu nào của đề này."; }
            return record(link,delivery,questions,Map.of(),null).map(value->"Đã chấm: "+score(value)+".").orElseGet(()->"Còn câu "+TelegramFormat.numbers(telegram.assigned(delivery).open())+" chưa trả lời.");
        }
        int position=Integer.parseInt(choice.group(2)),index=Integer.parseInt(choice.group(3));
        var definition=position>=1 && position<=questions.size()?questions.get(position-1).definition():null;
        if(definition==null || definition.type()!=QuestionType.SINGLE_CHOICE || index>=definition.prompt().options().size()) { return "Nút này không còn dùng được. Gõ /de để xem lại câu hỏi."; }
        boolean changed=telegram.assigned(delivery).answers().containsKey(position);
        var result=record(link,delivery,questions,Map.of(position,new Answer(definition.prompt().options().get(index).id(),null,null,null,null,null)),tap.message().messageId());
        return result.map(value->"Đã chấm: "+score(value)+".").orElseGet(()->(changed?"Đã đổi câu ":"Đã ghi câu ")+position+": "+TelegramFormat.letter(index)
                +". Còn câu "+TelegramFormat.numbers(telegram.assigned(delivery).open())+".");
    }
    private String score(TelegramDtos.Result result) { return "đúng "+result.correctAnswers()+"/"+result.totalQuestions()+" câu"; }
    /** Keeps the answers and shows them on the buttons, after any result so that the result is never held back. */
    private Optional<TelegramDtos.Result> record(TelegramLink link,TelegramDelivery delivery,List<QuestionBank.ReviewedQuestion> questions,Map<Integer,Answer> given,Long tapped) {
        var before=telegram.assigned(delivery);
        var result=save(link,delivery,questions,before,given);
        mark(link,delivery,questions,before,given,tapped);
        return result;
    }
    /** @param tapped the message with the tapped button; its own row may lack the ID when the send was never confirmed */
    private void mark(TelegramLink link,TelegramDelivery delivery,List<QuestionBank.ReviewedQuestion> questions,TelegramDtos.AssignedSet before,Map<Integer,Answer> given,Long tapped) {
        List<TelegramQueue.Draft> edits=new ArrayList<>();var rows=outgoing.findByDeliveryId(delivery.getId());
        for(var entry:new TreeMap<>(given).entrySet()) {
            int position=entry.getKey();var definition=questions.get(position-1).definition();
            if(definition.type()!=QuestionType.SINGLE_CHOICE || entry.getValue().equals(before.answers().get(position))) { continue; }
            // A repeated question has several copies in the chat; the newest ones are enough.
            Set<Long> messages=new LinkedHashSet<>();if(tapped!=null && tapped>0) { messages.add(tapped); }
            rows.stream().filter(row->row.getMessageId()!=null && row.getMethod().equals("sendMessage") && Integer.valueOf(position).equals(TelegramMessage.position(row.getContent())) && !TelegramMessage.continued(row.getContent()))
                    .sorted(Comparator.comparing(TelegramOutgoing::getAvailableAt).reversed()).limit(3).forEach(row->messages.add(row.getMessageId()));
            var buttons=format.choices(delivery.getId(),position,definition,entry.getValue().optionId());
            messages.forEach(message->edits.add(TelegramQueue.Draft.edit(message,buttons)));
        }
        if(!edits.isEmpty()) { queue.add(link,null,edits); }
    }
    /** Grades once when every question that can still arrive has an answer. An answer may be replaced until then. */
    private Optional<TelegramDtos.Result> save(TelegramLink link,TelegramDelivery delivery,List<QuestionBank.ReviewedQuestion> questions,TelegramDtos.AssignedSet before,Map<Integer,Answer> given) {
        Map<Integer,Answer> merged=new HashMap<>(before.answers());merged.putAll(given);
        var all=before.with(merged);var lost=queue.progress(delivery).lost(all);
        boolean complete=lost.containsAll(all.open());
        var set=complete?all.without(lost):all;delivery.assign(json.write(set));
        if(!complete) { return Optional.empty(); }
        queue.stop(delivery);
        Instant at=clock.instant();List<TelegramDtos.ItemResult> results=new ArrayList<>();
        // Only a due item moves forward, so early practice or a second copy cannot stretch its next review date.
        Set<String> due=review.dueItems(link.getAccountId(),null,null,1000).stream().map(ReviewInboxService.DueItem::knowledgeKey).collect(java.util.stream.Collectors.toSet());
        for(int i=0;i<questions.size();i++) {
            if(set.dropped().contains(i+1)) { continue; }
            var question=questions.get(i);var ref=set.questions().get(i);var answer=merged.get(i+1);var feedback=bank.feedback(question.definition());
            boolean correct=Boolean.TRUE.equals(grader.grade(question.definition(),answer).correct()),advances=!correct || due.remove(question.knowledgeKey());
            UUID event=UUID.nameUUIDFromBytes((delivery.getId()+":"+(i+1)).getBytes(StandardCharsets.UTF_8));
            Instant next=!advances?null:review.recordTelegramResult(link.getAccountId(),ref.reviewItemId(),new MistakeSource(question.knowledgeKey(),question.knowledgeTitle(),question.area(),question.level(),
                    ref.lessonId(),question.id(),event,at,ReviewSource.TELEGRAM,answer,feedback),correct);
            results.add(new TelegramDtos.ItemResult(i+1,question.id(),answer,correct,feedback,format.solution(question.definition()),next));
        }
        var result=new TelegramDtos.Result(results.size(),(int)results.stream().filter(TelegramDtos.ItemResult::correct).count(),at,List.copyOf(results));
        delivery.grade(json.write(result),at);
        queue.say(link,feedback(link,delivery,result));
        return Optional.of(result);
    }
    private List<TelegramMessage> feedback(TelegramLink link,TelegramDelivery delivery,TelegramDtos.Result result) { return format.feedback(result,telegram.assigned(delivery).dropped(),telegram.zone(link.getAccountId()),bank::prompt); }
}
