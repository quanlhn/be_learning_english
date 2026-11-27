package com.learningenglish.telegram;

import java.util.*;
import java.util.regex.Pattern;
import com.learningenglish.learning.*;
import com.learningenglish.learning.LearningDtos.Answer;
import com.learningenglish.learning.QuestionDefinition.Part;
import org.springframework.stereotype.Component;

/** Plain text only; no parse_mode and no private rules/transcript in an unanswered message. */
@Component
public class TelegramFormat {
    public List<String> questions(UUID delivery, List<QuestionBank.ReviewedQuestion> questions) {
        StringBuilder text = new StringBuilder("Lượt " + delivery + "\n");
        for (int i=0; i<questions.size(); i++) {
            var d=questions.get(i).definition(); var p=d.prompt();
            text.append("\nCâu ").append(i+1).append(" — ").append(p.instruction()).append('\n').append(p.text()).append('\n');
            if (p.context()!=null) { text.append(p.context()).append('\n'); }
            parts(text,p.options(),true); parts(text,p.tiles(),false); parts(text,p.sentences(),false); parts(text,p.errorSegments(),false);
            if (p.audioUrl()!=null) { text.append("Audio: ").append(p.audioUrl()).append('\n'); }
            text.append("Cú pháp: ").append(syntax(d.type())).append('\n');
        }
        text.append("\nReply vào tin đề của lượt này. ");
        if (questions.size()>1) { text.append("Mỗi câu một dòng dạng 1=B, 2=made; đủ mọi số câu, không lặp số. Không dùng dấu phẩy để tách các dòng."); }
        else { text.append("Gửi trực tiếp đáp án, ví dụ B hoặc made."); }
        return chunks(text.toString());
    }
    private void parts(StringBuilder b, List<Part> parts, boolean letters) {
        for(int i=0;i<parts.size();i++) { b.append(letters?label(i):parts.get(i).id()).append(": ").append(parts.get(i).text()).append('\n'); }
    }
    private String syntax(QuestionType type) {
        return switch(type) {
            case SINGLE_CHOICE -> "B (mã phương án)";
            case TEXT_INPUT -> "made (nội dung điền từ)";
            case WORD_ASSEMBLY, SENTENCE_ORDER -> "t1,t2,t3 (mã từng mảnh theo thứ tự, dùng đủ một lần)";
            case ERROR_CORRECTION -> "segmentId|nội dung sửa";
            case READING_EVIDENCE -> "B|sentenceId";
            case SELF_RECORDING -> throw new IllegalArgumentException("Unscored Telegram content.");
        };
    }
    public List<Answer> parse(String text, List<QuestionBank.ReviewedQuestion> questions) {
        if (text==null || text.isBlank() || text.length()>10000) { throw syntaxError("Gửi đáp án văn bản không trống, tối đa 10000 ký tự."); }
        Map<Integer,String> values=new HashMap<>();
        if(questions.size()==1) { values.put(1,text.strip()); }
        else {
            var pattern=Pattern.compile("^(\\d+)\\s*=\\s*(.+)$");
            for(String line:text.strip().split("\\R",-1)) {
                var matcher=pattern.matcher(line.strip());
                if(!matcher.matches() || matcher.group(1).length()>2) { throw syntaxError("Mỗi dòng phải có dạng số=đáp án, ví dụ 1=B."); }
                int number=Integer.parseInt(matcher.group(1));
                if(number<1 || number>questions.size() || values.putIfAbsent(number,matcher.group(2).strip())!=null) {
                    throw syntaxError("Số câu ngoài đề hoặc bị lặp: " + number + ".");
                }
            }
            for(int i=1;i<=questions.size();i++) { if(!values.containsKey(i)) { throw syntaxError("Thiếu đáp án câu " + i + ". Gửi lại toàn bộ bài."); } }
        }
        List<Answer> result=new ArrayList<>();
        for(int i=0;i<questions.size();i++) {
            var d=questions.get(i).definition(); String value=values.get(i+1);
            if(value.length()>2000) { throw syntaxError("Đáp án câu " + (i+1) + " quá dài."); }
            String option=null, answer=null, segment=null, evidence=null; List<String> tiles=List.of();
            switch(d.type()) {
                case SINGLE_CHOICE -> option=option(value,d.prompt().options());
                case TEXT_INPUT -> answer=value;
                case WORD_ASSEMBLY, SENTENCE_ORDER -> tiles=Arrays.stream(value.split(",",-1)).map(String::strip).toList();
                case ERROR_CORRECTION, READING_EVIDENCE -> {
                    var pair=value.split("\\|",2);
                    if(pair.length!=2 || pair[0].isBlank() || pair[1].isBlank()) { throw syntaxError("Câu " + (i+1) + " cần hai phần ngăn bằng |."); }
                    if(d.type()==QuestionType.ERROR_CORRECTION) { segment=pair[0].strip(); answer=pair[1].strip(); }
                    else { option=option(pair[0].strip(),d.prompt().options()); evidence=pair[1].strip(); }
                }
                default -> throw syntaxError("Dạng câu chưa hỗ trợ.");
            }
            result.add(new Answer(option,answer,tiles,segment,evidence,null));
        }
        return List.copyOf(result);
    }
    private String option(String value,List<Part> parts) {
        for(int i=0;i<parts.size();i++) { if(label(i).equalsIgnoreCase(value)) { return parts.get(i).id(); } }
        throw syntaxError("Chọn mã phương án hiển thị trong đề (A, B, ...).");
    }
    private String label(int index) { return index<26?String.valueOf((char)('A'+index)):"A"+(char)('A'+index-26); }
    public List<String> feedback(TelegramDtos.Result result) {
        StringBuilder b=new StringBuilder("Kết quả: " + result.correctAnswers() + "/" + result.totalQuestions() + "\n");
        for(var value:result.answers()) {
            b.append("Câu ").append(value.position()).append(value.correct()?": Đúng. ":": Sai. ");
            b.append(value.feedback().explanation()).append('\n');
            b.append("Đáp án: ").append(value.expectedAnswer()).append('\n');
            if(value.nextDueAt()!=null) { b.append("Lần ôn tiếp: ").append(value.nextDueAt()).append('\n'); }
        }
        return chunks(b.toString());
    }
    public List<String> chunks(String text) {
        List<String> result=new ArrayList<>();
        for(int start=0;start<text.length();) {
            int remaining=text.codePointCount(start,text.length());
            int end=text.offsetByCodePoints(start,Math.min(3900,remaining));
            result.add(text.substring(start,end)); start=end;
        }
        return List.copyOf(result);
    }
    public String solution(QuestionDefinition definition) {
        var r=definition.rules();var p=definition.prompt();
        if(definition.type()==QuestionType.SINGLE_CHOICE || definition.type()==QuestionType.READING_EVIDENCE) {
            List<String> labels=new ArrayList<>();
            for(int i=0;i<p.options().size();i++) { if(r.correctOptionIds().contains(p.options().get(i).id())) { labels.add(label(i)+" ("+p.options().get(i).text()+")"); } }
            return String.join(" / ",labels)+(definition.type()==QuestionType.READING_EVIDENCE?" | "+String.join(",",r.correctEvidenceIds()):"");
        }
        if(definition.type()==QuestionType.SENTENCE_ORDER) { return r.acceptedOrders().stream().map(order->String.join(",",order)).reduce((a,b)->a+" / "+b).orElse(""); }
        return (definition.type()==QuestionType.ERROR_CORRECTION?r.errorSegmentId()+"|":"")+String.join(" / ",r.acceptedText());
    }
    private LearningProblem syntaxError(String detail) { return LearningProblem.invalid("answer",detail); }
}
