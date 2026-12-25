package com.learningenglish.telegram;

import java.nio.ByteBuffer;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import com.learningenglish.account.*;
import com.learningenglish.dictionary.DictionaryDtos;
import com.learningenglish.learning.*;
import com.learningenglish.learning.LearningDtos.Answer;
import com.learningenglish.learning.QuestionDefinition.*;
import org.springframework.stereotype.Component;

/** Vietnamese chat messages as escaped Telegram HTML; an unanswered message never carries rules, explanation or transcript. */
@Component
public class TelegramFormat {
    static final Pattern CHOICE=Pattern.compile("^a:([A-Za-z0-9_-]{22}):(\\d{1,2}):(\\d{1,2})$");
    /** Buttons under the notice about questions that did not arrive: send again, or grade what was seen. */
    static final Pattern PARTIAL=Pattern.compile("^([df]):([A-Za-z0-9_-]{22})$");
    /** A word in the result list of /dict. */
    static final Pattern WORD=Pattern.compile("^w:([A-Za-z0-9_-]{22})$");
    static final String MORE_NEW="hoc",MORE_REVIEW="on";
    private static final DateTimeFormatter MOMENT=DateTimeFormatter.ofPattern("HH:mm, dd/MM/yyyy"),DAY=DateTimeFormatter.ofPattern("dd/MM"),CLOCK=DateTimeFormatter.ofPattern("HH:mm");
    private static final List<List<TelegramMessage.Button>> NEXT=List.of(List.of(new TelegramMessage.Button("Học tiếp",MORE_NEW),new TelegramMessage.Button("Ôn tập",MORE_REVIEW)));

    /** One message per question, so each has its own buttons and can be answered alone. */
    public List<TelegramMessage> questions(UUID delivery,String intro,List<QuestionBank.ReviewedQuestion> questions,List<Integer> positions) {
        List<TelegramMessage> result=new ArrayList<>();
        for(int position:positions) {
            String body=question(questions.get(position-1).definition(),position,questions.size());
            var parts=TelegramHtml.split(result.isEmpty()?intro+"\n\n"+body:body);
            for(int i=0;i<parts.size();i++) {
                boolean last=i==parts.size()-1;
                result.add(new TelegramMessage(parts.get(i),last?choices(delivery,position,questions.get(position-1).definition(),null):List.of(),position,!last));
            }
        }
        return List.copyOf(result);
    }
    /** @param area null when a review mixes skills */
    public String intro(TelegramDtos.Purpose purpose,StudyArea area,EnglishLevel level,int count,int requested) {
        String title="<b>"+label(purpose)+(area==null?"":": "+topic(area,level))+"</b>";
        String size=count<requested?(purpose==TelegramDtos.Purpose.REVIEW?"Lần này có "+count+" mục cần ôn.":"Chỉ còn "+count+" câu mới phù hợp."):count>1?"Đề có "+count+" câu.":"";
        return title+(size.isEmpty()?"":"\n"+size)+(count>1?" Trả lời câu nào trước cũng được, đủ câu bot sẽ chấm.":"");
    }
    private String question(QuestionDefinition definition,int position,int total) {
        var prompt=definition.prompt();StringBuilder text=new StringBuilder();
        if(total>1) { text.append("<b>Câu ").append(position).append('/').append(total).append("</b>\n"); }
        // Web wording such as "Bấm các thẻ" has no tiles to tap here; the guide below explains typing instead.
        if(prompt.tiles().isEmpty() || prompt.instruction()==null || !prompt.instruction().contains("Bấm")) { block(text,"i",prompt.instruction()); }
        if(prompt.context()!=null && !shownAsSentences(prompt)) { text.append(TelegramHtml.escape(prompt.context().strip())).append("\n\n"); }
        list(text,prompt.sentences());
        block(text,"b",prompt.text());
        for(int i=0;i<prompt.options().size();i++) { text.append("<b>").append(letter(i)).append(".</b> ").append(TelegramHtml.escape(prompt.options().get(i).text())).append('\n'); }
        if(!prompt.options().isEmpty()) { text.append('\n'); }
        if(definition.type()==QuestionType.WORD_ASSEMBLY) { text.append(letters(prompt.tiles())); } else { list(text,prompt.tiles()); }
        list(text,prompt.errorSegments());
        if(prompt.audioUrl()!=null) {
            text.append(prompt.audioUrl().matches("(?i)^https://\\S+$")?"<a href=\""+TelegramHtml.escape(prompt.audioUrl())+"\">Nghe bản ghi</a>":"Phần nghe của câu này chỉ mở được trên web.").append("\n\n");
        }
        boolean numbered=total>1;
        if(definition.type()==QuestionType.SINGLE_CHOICE) { return text.append("Bấm nút bên dưới hoặc nhắn <code>").append(numbered?position+"=":"").append("B</code>.").toString(); }
        text.append(numbered?"Reply tin này với ":"Nhắn ").append(guide(definition.type(),position));
        if(numbered) { text.append(" Không Reply thì thêm <code>").append(position).append("=</code> ở đầu."); }
        return text.toString();
    }
    private void block(StringBuilder text,String tag,String value) { if(value!=null && !value.isBlank()) { text.append(TelegramHtml.wrap(tag,value)).append("\n\n"); } }
    private void list(StringBuilder text,List<Part> parts) {
        for(int i=0;i<parts.size();i++) { text.append("<b>").append(TelegramHtml.escape(number(parts,i))).append(".</b> ").append(TelegramHtml.escape(parts.get(i).text())).append('\n'); }
        if(!parts.isEmpty()) { text.append('\n'); }
    }
    /** Letters in one line. Monospace also keeps Telegram from turning "/l" into a command link. */
    private String letters(List<Part> tiles) {
        var shown=tiles.stream().map(part->part.text().strip()).filter(text->!text.isEmpty()).toList();
        boolean single=shown.stream().allMatch(text->text.length()==1 && !text.equals("/"));
        return "<code>"+TelegramHtml.escape(String.join(single?"/":" / ",shown))+"</code>\n\n";
    }
    /** Reading passages often repeat every numbered evidence sentence. */
    private boolean shownAsSentences(Prompt prompt) { return !prompt.sentences().isEmpty() && prompt.sentences().stream().allMatch(part->prompt.context().contains(part.text())); }
    /** Example digits differ from the question number, so the two are not mixed up. */
    private String guide(QuestionType type,int position) {
        String order=position==3?"2 1 3":"3 1 2",part=position==2?"1":"2";
        return switch(type) {
            case TEXT_INPUT -> "phần cần điền.";
            case WORD_ASSEMBLY -> "cả từ ghép được.";
            case SENTENCE_ORDER -> "thứ tự các mảnh, ví dụ <code>"+order+"</code>, hoặc gõ cả câu.";
            case ERROR_CORRECTION -> "số của phần sai và cách sửa, ví dụ <code>"+part+" cách sửa</code>.";
            case READING_EVIDENCE -> "chữ của đáp án và số câu chứng minh, ví dụ <code>B "+part+"</code>.";
            case SINGLE_CHOICE, SELF_RECORDING, MATCHING -> throw new IllegalArgumentException("Unscored Telegram content.");
        };
    }
    /** @param chosen option that gets a check mark, or null */
    List<List<TelegramMessage.Button>> choices(UUID delivery,int position,QuestionDefinition definition,String chosen) {
        if(definition.type()!=QuestionType.SINGLE_CHOICE) { return List.of(); }
        List<List<TelegramMessage.Button>> rows=new ArrayList<>();
        for(int i=0;i<definition.prompt().options().size();i++) {
            if(i%4==0) { rows.add(new ArrayList<>()); }
            rows.get(rows.size()-1).add(new TelegramMessage.Button((definition.prompt().options().get(i).id().equals(chosen)?"✓ ":"")+letter(i),"a:"+shortId(delivery)+":"+position+":"+i));
        }
        return rows;
    }
    static String shortId(UUID id) { return Base64.getUrlEncoder().withoutPadding().encodeToString(ByteBuffer.allocate(16).putLong(id.getMostSignificantBits()).putLong(id.getLeastSignificantBits()).array()); }
    static UUID longId(String value) { var bytes=ByteBuffer.wrap(Base64.getUrlDecoder().decode(value));return new UUID(bytes.getLong(),bytes.getLong()); }
    static String letter(int index) { return index<26?String.valueOf((char)('A'+index)):"A"+(char)('A'+index-26); }
    /** Shown number of a tile, sentence or segment; ids that are numbers themselves are kept to stay unambiguous. */
    static String number(List<Part> parts,int index) { return parts.stream().anyMatch(part->part.id().matches("\\d+"))?parts.get(index).id():String.valueOf(index+1); }

    /**
     * @param dropped questions that never arrived and were not graded
     * @param prompts reads the question of a graded version; empty when it is no longer available
     */
    public List<TelegramMessage> feedback(TelegramDtos.Result result,Collection<Integer> dropped,ZoneId zone,Function<UUID,Optional<Prompt>> prompts) {
        StringBuilder text=new StringBuilder();boolean several=result.totalQuestions()+dropped.size()>1;
        if(several) { text.append("<b>Kết quả: đúng ").append(result.correctAnswers()).append('/').append(result.totalQuestions()).append(" câu</b>\n\n"); }
        for(var item:result.answers()) {
            text.append(item.correct()?"✅ ":"❌ ").append("<b>").append(several?"Câu "+item.position()+": ":"").append(item.correct()?(several?"đúng":"Đúng rồi"):(several?"chưa đúng":"Chưa đúng")).append("</b>\n");
            if(!item.correct()) { prompts.apply(item.questionVersionId()).ifPresent(prompt->text.append("Bạn trả lời: ").append(TelegramHtml.escape(given(item.answer(),prompt))).append('\n')); }
            text.append("Đáp án: ").append(TelegramHtml.escape(item.expectedAnswer())).append('\n');
            line(text,"Vì sao: ",item.feedback().explanation());line(text,"Ví dụ: ",item.feedback().example());
            if(item.nextDueAt()!=null) { text.append(item.nextDueAt().isAfter(result.submittedAt())?"Ôn lại lúc "+moment(item.nextDueAt(),zone):"Ôn lại được ngay: gõ /on").append('\n'); }
            text.append('\n');
        }
        if(!dropped.isEmpty()) { text.append("Câu ").append(numbers(dropped)).append(" không gửi được nên không tính.\n"); }
        var parts=TelegramHtml.split(text.toString());List<TelegramMessage> messages=new ArrayList<>();
        for(int i=0;i<parts.size();i++) { messages.add(new TelegramMessage(parts.get(i),i==parts.size()-1?NEXT:List.of(),null)); }
        return List.copyOf(messages);
    }
    private void line(StringBuilder text,String label,String value) { if(value!=null && !value.isBlank()) { text.append(label).append(TelegramHtml.escape(value.strip())).append('\n'); } }
    private String given(Answer answer,Prompt prompt) {
        List<String> parts=new ArrayList<>();
        if(answer.optionId()!=null) { parts.add(choice(prompt.options(),answer.optionId())); }
        if(!answer.tileIds().isEmpty()) {
            // Single letters spell a word; longer pieces are words of a sentence.
            boolean letters=prompt.tiles().stream().allMatch(part->part.text().length()==1);
            parts.add(answer.tileIds().stream().map(id->text(prompt.tiles(),id)).collect(Collectors.joining(letters?"":" ")));
        }
        if(answer.segmentId()!=null) { parts.add(text(prompt.errorSegments(),answer.segmentId())+" →"); }
        if(answer.text()!=null) { parts.add(answer.text()); }
        if(answer.evidenceId()!=null) { parts.add("câu chứng minh "+position(prompt.sentences(),answer.evidenceId())); }
        return String.join(" ",parts);
    }
    public String solution(QuestionDefinition definition) {
        var rules=definition.rules();var prompt=definition.prompt();
        return switch(definition.type()) {
            case SINGLE_CHOICE -> rules.correctOptionIds().stream().map(id->choice(prompt.options(),id)).collect(Collectors.joining(" / "));
            case READING_EVIDENCE -> rules.correctOptionIds().stream().map(id->choice(prompt.options(),id)).collect(Collectors.joining(" / "))
                    +", câu chứng minh "+rules.correctEvidenceIds().stream().map(id->position(prompt.sentences(),id)).collect(Collectors.joining(" hoặc "));
            case SENTENCE_ORDER -> rules.acceptedOrders().stream().map(order->order.stream().map(id->text(prompt.tiles(),id)).collect(Collectors.joining(" "))).distinct().collect(Collectors.joining(" / "));
            case ERROR_CORRECTION -> text(prompt.errorSegments(),rules.errorSegmentId())+" → "+String.join(" / ",rules.acceptedText());
            default -> String.join(" / ",rules.acceptedText());
        };
    }
    private String choice(List<Part> options,String id) {
        for(int i=0;i<options.size();i++) { if(options.get(i).id().equals(id)) { return letter(i)+" ("+options.get(i).text()+")"; } }
        return id;
    }
    private String text(List<Part> parts,String id) { return parts.stream().filter(part->part.id().equals(id)).map(Part::text).findFirst().orElse(id); }
    private String position(List<Part> parts,String id) {
        for(int i=0;i<parts.size();i++) { if(parts.get(i).id().equals(id)) { return number(parts,i); } }
        return id;
    }

    /** @param finished every question that did arrive has an answer */
    public TelegramMessage partlySent(UUID delivery,Collection<Integer> lost,boolean finished) {
        List<TelegramMessage.Button> buttons=new ArrayList<>(List.of(new TelegramMessage.Button("Gửi lại","d:"+shortId(delivery))));
        if(finished) { buttons.add(new TelegramMessage.Button("Chấm câu đã làm","f:"+shortId(delivery))); }
        return new TelegramMessage("Câu "+numbers(lost)+" của đề này không gửi được. Đáp án bạn đã trả lời vẫn được giữ. "
                +(finished?"Gửi lại câu thiếu, hoặc chấm các câu đã làm?":"Bấm nút để nhận lại, hoặc trả lời các câu đã nhận, bot sẽ chấm những câu đó."),List.of(buttons),null);
    }
    public record Reminder(UUID delivery,TelegramDtos.Purpose purpose,Instant sentAt,int open) { }
    /** The questions themselves come only after a tap, so a reminder never floods the chat. */
    public TelegramMessage reminder(List<Reminder> lessons,ZoneId zone) {
        int open=lessons.stream().mapToInt(Reminder::open).sum();var only=lessons.size()==1?lessons.get(0):null;
        String text="<b>Nhắc bạn: còn "+open+" câu chưa trả lời</b>\n"+(only!=null?"Đề "+label(only.purpose()).toLowerCase(Locale.ROOT)+" gửi lúc "+moment(only.sentAt(),zone)+".":"Trong "+lessons.size()+" đề bot đã gửi.")+" Bấm nút để nhận lại câu hỏi.";
        return new TelegramMessage(text,lessons.stream().map(lesson->List.of(new TelegramMessage.Button(only!=null?"Gửi lại câu hỏi":label(lesson.purpose())+", "+CLOCK.format(lesson.sentAt().atZone(zone))+": "+lesson.open()+" câu",
                "d:"+shortId(lesson.delivery())))).toList(),null,false,lessons.stream().collect(Collectors.toMap(Reminder::delivery,Reminder::open)));
    }
    private static final int BUTTON_TEXT=60,SHORT_WORD=16,MAX_SENSES=12;
    private static final Map<String,String> TYPES=Map.of("phrasal_verb","cụm động từ","idiom","thành ngữ","collocation","kết hợp từ","phrase","cụm từ","proverb","tục ngữ");
    private static final Map<String,String> PARTS=Map.ofEntries(Map.entry("noun","danh từ"),Map.entry("verb","động từ"),Map.entry("adjective","tính từ"),Map.entry("adverb","trạng từ"),
            Map.entry("preposition","giới từ"),Map.entry("conjunction","liên từ"),Map.entry("pronoun","đại từ"),Map.entry("determiner","từ hạn định"),Map.entry("interjection","thán từ"));
    /** One button per headword, best match first; two short words share a row. */
    public TelegramMessage matches(DictionaryDtos.Search found,String query) {
        if(found.items().isEmpty()) { return TelegramMessage.text("Không tìm thấy \""+query+"\". Kiểm tra lại chính tả, hoặc thử một phần của từ."); }
        List<List<TelegramMessage.Button>> rows=new ArrayList<>();boolean open=false;
        for(var item:found.items()) {
            boolean small=item.headword().length()<=SHORT_WORD;
            String label=item.headword().length()<=BUTTON_TEXT?item.headword():item.headword().substring(0,BUTTON_TEXT-1)+"…";
            var button=new TelegramMessage.Button(label,"w:"+shortId(item.id()));
            if(small && open) { rows.get(rows.size()-1).add(button);open=false; }
            else { rows.add(new ArrayList<>(List.of(button)));open=small; }
        }
        return new TelegramMessage("<b>Tra cứu: "+TelegramHtml.escape(query)+"</b>\n"+(found.byWord()?"Chưa có mục cho cả cụm. Đây là các từ trong cụm.":"Có "+found.items().size()+" kết quả phù hợp nhất.")+" Bấm một từ để xem nghĩa.",rows,null);
    }
    /** The first senses of every part of speech in turn, so a long noun never hides the verb; the order of the entry stays. */
    private static List<DictionaryDtos.Sense> chosen(List<DictionaryDtos.Sense> senses) {
        Map<String,Integer> seen=new HashMap<>();Map<DictionaryDtos.Sense,Integer> turn=new IdentityHashMap<>();
        for(var sense:senses) { turn.put(sense,seen.merge(sense.type()+" "+sense.partOfSpeech(),1,Integer::sum)); }
        var kept=Collections.newSetFromMap(new IdentityHashMap<DictionaryDtos.Sense,Boolean>());
        senses.stream().sorted(Comparator.comparing(turn::get)).limit(MAX_SENSES).forEach(kept::add);
        return senses.stream().filter(kept::contains).toList();
    }
    public List<TelegramMessage> entry(DictionaryDtos.Entry entry) {
        StringBuilder text=new StringBuilder("<b>"+TelegramHtml.escape(entry.headword())+"</b>");
        if(entry.ipaUk()!=null) { text.append("  ").append(TelegramHtml.escape(entry.ipaUk())); }
        if(entry.ipaUs()!=null && !entry.ipaUs().equals(entry.ipaUk())) { text.append("  (Mỹ) ").append(TelegramHtml.escape(entry.ipaUs())); }
        text.append('\n');String heading="";int number=0;
        for(var sense:chosen(entry.senses())) {
            String own=TYPES.containsKey(sense.type())?TYPES.get(sense.type()):PARTS.getOrDefault(sense.partOfSpeech(),"");
            if(!own.equals(heading)) { heading=own;number=0;text.append(own.isEmpty()?"\n":"\n<i>"+own+"</i>\n"); }
            text.append("<b>").append(++number).append(".</b> ").append(TelegramHtml.escape(sense.meaning()==null?"(chưa có nghĩa tiếng Việt)":sense.meaning()));
            if(sense.level()!=null) { text.append(" [").append(sense.level()).append(']'); }
            text.append('\n');
            line(text,"",sense.definition());
            if(sense.example()!=null) { text.append("<i>").append(TelegramHtml.escape(sense.example())).append("</i>\n"); }
            if(!sense.synonyms().isEmpty()) { line(text,"Đồng nghĩa: ",String.join(", ",sense.synonyms())); }
            if(!sense.antonyms().isEmpty()) { line(text,"Trái nghĩa: ",String.join(", ",sense.antonyms())); }
        }
        if(entry.senses().size()>MAX_SENSES) { text.append("\nCòn ").append(entry.senses().size()-MAX_SENSES).append(" nghĩa khác, xem ở mục Tra cứu trên web.\n"); }
        var idioms=entry.related().stream().filter(value->value.type().equals("idiom")).limit(5).toList();
        if(!idioms.isEmpty()) {
            text.append("\n<b>Thành ngữ</b>\n");
            idioms.forEach(value->text.append(TelegramHtml.escape(value.headword())).append(value.meaning()==null?"":": "+TelegramHtml.escape(value.meaning())).append('\n'));
        }
        return TelegramHtml.split(text.toString()).stream().map(TelegramMessage::html).toList();
    }
    /** @param lead line shown above the guide, may be empty */
    public TelegramMessage help(String lead) {
        return new TelegramMessage((lead.isEmpty()?"":TelegramHtml.escape(lead)+"\n\n")+"""
                <b>Cách trả lời</b>
                Câu trắc nghiệm: bấm nút A, B, C, D. Câu khác: nhắn đáp án vào khung chat.
                Đề nhiều câu: thêm số câu, ví dụ <code>2=made</code>, hoặc Reply đúng tin của câu đó. Trả lời từng câu, đủ câu bot sẽ chấm.
                Tin không Reply được tính cho đề chưa xong bot gửi gần nhất, trong 24 giờ.

                <b>Lệnh</b>
                /hoc: lấy đề mới ngay. Chọn thêm được: <code>/hoc ngữ pháp C1 3</code>
                /on: ôn các mục đến hạn
                /de: gửi lại câu chưa trả lời
                /dict: tra từ hoặc thành ngữ, ví dụ <code>/dict bar</code>
                /thongke: kết quả và chuỗi ngày học
                /lich: xem lịch gửi bài
                /tamdung: tạm dừng lịch
                /tieptuc: bật lại lịch
                /help: xem hướng dẫn này""",NEXT,null);
    }
    public TelegramMessage schedule(TelegramDtos.ScheduleView schedule) {
        String days=schedule.daysOfWeek().size()==7?"mỗi ngày":schedule.daysOfWeek().stream().sorted().map(TelegramFormat::day).collect(Collectors.joining(", "));
        return TelegramMessage.html("<b>Lịch gửi bài: "+(schedule.enabled()?"đang bật":"đang tạm dừng")+"</b>\n"+schedule.times().stream().map(CLOCK::format).collect(Collectors.joining(", "))+", "+days+" (múi giờ "+TelegramHtml.escape(schedule.timezone())+")\n"
                +label(schedule.purpose())+": "+topic(schedule.area(),schedule.level())+", "+schedule.questionCount()+" câu mỗi lượt\n"
                +(schedule.reminderMinutes()==null?"":"Nhắc sau "+duration(schedule.reminderMinutes())+" nếu chưa làm xong\n")
                +(schedule.quietFrom()==null?"":"Giờ yên lặng: "+CLOCK.format(schedule.quietFrom())+" đến "+CLOCK.format(schedule.quietTo())+"\n")
                +(schedule.nextRunAt()==null?"Gõ /tieptuc để bật lại.":"Lần gửi tới: "+moment(schedule.nextRunAt(),ZoneId.of(schedule.timezone()))+". Gõ /tamdung để tạm dừng.")+"\nĐổi lịch trong trang Telegram trên web.");
    }
    public TelegramMessage statistics(TelegramDtos.Statistics stats,long due) {
        if(stats.gradedDeliveries()==0) { return TelegramMessage.text("Bạn chưa làm xong đề nào qua Telegram. Gõ /hoc để bắt đầu."); }
        StringBuilder text=new StringBuilder("<b>Thống kê Telegram</b>\nChuỗi ngày học: "+stats.currentStreakDays()+" ngày (dài nhất "+stats.longestStreakDays()+" ngày)\n");
        if(stats.currentStreakDays()>0 && !stats.practisedToday()) { text.append("Hôm nay chưa làm đề nào. Làm một đề để giữ chuỗi.\n"); }
        text.append("Đã làm ").append(stats.gradedDeliveries()).append(" đề, ").append(stats.answeredQuestions()).append(" câu, đúng ").append(stats.correctAnswers()).append(" câu (").append(Math.round(100.0*stats.correctAnswers()/Math.max(1,stats.answeredQuestions()))).append("%)\n");
        text.append("Mục đến hạn ôn: ").append(due).append(due>0?". Gõ /on để ôn.":"").append("\n\n<b>7 ngày qua</b>\n");
        for(var day:stats.lastSevenDays()) { text.append(DAY.format(day.date())).append(": ").append(day.questions()==0?"không làm":"đúng "+day.correct()+"/"+day.questions()+" câu").append('\n'); }
        return TelegramMessage.html(text.toString().strip());
    }
    private static String duration(int minutes) { return minutes<60?minutes+" phút":minutes/60+" giờ"+(minutes%60==0?"":" "+minutes%60+" phút"); }
    static String moment(Instant at,ZoneId zone) { return MOMENT.format(at.atZone(zone)); }
    static String numbers(Collection<Integer> positions) { return positions.stream().sorted().map(String::valueOf).collect(Collectors.joining(", ")); }
    static String topic(StudyArea area,EnglishLevel level) { return label(area)+" "+level; }
    static String label(TelegramDtos.Purpose purpose) { return purpose==TelegramDtos.Purpose.REVIEW?"Ôn tập":"Học mới"; }
    static String label(StudyArea area) {
        return switch(area) { case VOCABULARY -> "Từ vựng";case GRAMMAR -> "Ngữ pháp";case PRONUNCIATION -> "Phát âm";case READING -> "Đọc";case LISTENING -> "Nghe"; };
    }
    private static String day(DayOfWeek day) { return day==DayOfWeek.SUNDAY?"Chủ nhật":"Thứ "+List.of("Hai","Ba","Tư","Năm","Sáu","Bảy").get(day.ordinal()); }
}
