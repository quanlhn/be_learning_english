package com.learningenglish.telegram;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;
import com.learningenglish.learning.*;
import com.learningenglish.learning.LearningDtos.Answer;
import com.learningenglish.learning.QuestionDefinition.Part;
import org.springframework.stereotype.Component;

/** Reads chat text into answers. Errors are shown to the learner, so they never hint at the answer key. */
@Component
public class TelegramAnswers {
    private static final Pattern NUMBERED=Pattern.compile("^(\\d{1,2})\\s*(?:=|[.):]\\s)\\s*(.+)$");
    private static final Pattern LETTER=Pattern.compile("(\\d{1,2})\\s*[=.):]?\\s*([A-Za-z])");
    private static final Pattern LETTERS=Pattern.compile("^"+LETTER.pattern()+"(?:[\\s,;]+"+LETTER.pattern()+")*$");
    private static final Pattern VIETNAMESE=Pattern.compile("[\\u00C0-\\u00C3\\u00C8-\\u00CA\\u00CC\\u00CD\\u00D2-\\u00D5\\u00D9\\u00DA\\u00DD\\u00E0-\\u00E3\\u00E8-\\u00EA\\u00EC\\u00ED\\u00F2-\\u00F5\\u00F9\\u00FA\\u00FD\\u0102\\u0103\\u0110\\u0111\\u0128\\u0129\\u0168\\u0169\\u01A0\\u01A1\\u01AF\\u01B0\\u1EA0-\\u1EF9]");
    private static final int MAX_ASSEMBLED_TILES=12;

    /**
     * Answers by question number; the message may cover only some questions.
     * @param replied question shown in the message being replied to, if any
     * @param open questions still waiting for an answer
     */
    public Map<Integer,Answer> parse(String text,List<QuestionBank.ReviewedQuestion> questions,Integer replied,List<Integer> open) {
        if(text==null || text.isBlank() || text.length()>10000) { throw problem("Hãy nhắn đáp án bằng chữ, tối đa 10000 ký tự."); }
        Map<Integer,String> values=questions.size()==1?single(text.strip(),questions.get(0).definition()):several(text.strip(),questions,replied,open);
        Map<Integer,Answer> result=new TreeMap<>();
        values.forEach((position,value)->result.put(position,answer(questions.get(position-1).definition(),position,value)));
        return result;
    }
    private Map<Integer,String> single(String text,QuestionDefinition definition) {
        var numbered=NUMBERED.matcher(text);
        return Map.of(1,numbered.matches() && numbered.group(1).equals("1")?numbered.group(2).strip():withoutNumber(text,definition,1));
    }
    /** "2. made" or "2A" about question 2 means "made" or "A", unless the number belongs to the answer, as in "2 hours". */
    private String withoutNumber(String text,QuestionDefinition definition,int position) {
        // Only before a whole word: "2 1" still means the second piece, then the first.
        if(definition.type()==QuestionType.WORD_ASSEMBLY) { return text.replaceFirst("^"+position+"\\s*[.):]?\\s*(?=\\p{L}+$)",""); }
        boolean choice=definition.type()==QuestionType.SINGLE_CHOICE;
        if(!choice && definition.type()!=QuestionType.TEXT_INPUT) { return text; }
        var own=Pattern.compile("^"+position+(choice?"\\s*[.):]?\\s*([A-Za-z])$":"(?:\\s*[.):]\\s+|\\s*[.):](?=\\D)|\\s+)(.+)$")).matcher(text);
        if(!own.matches()) { return text; }
        var number=Pattern.compile("^"+position+"\\b");
        return !choice && !number.matcher(own.group(1)).find() && definition.rules().acceptedText().stream().anyMatch(key->number.matcher(key.strip()).find())?text:own.group(1);
    }
    private Map<Integer,String> several(String text,List<QuestionBank.ReviewedQuestion> questions,Integer replied,List<Integer> open) {
        Map<Integer,String> values=new TreeMap<>();
        // "2 a" in a reply is part 2 of the replied question; only "=" points to another question.
        if(replied!=null && !text.contains("=")) { values.put(replied,withoutNumber(text,questions.get(replied-1).definition(),replied));return values; }
        if(LETTERS.matcher(text).matches()) {
            var letters=LETTER.matcher(text);Map<Integer,String> found=new TreeMap<>();boolean choices=true;
            while(letters.find()) {
                int position=Integer.parseInt(letters.group(1));put(found,position,letters.group(2),questions.size());
                choices&=questions.get(position-1).definition().type()==QuestionType.SINGLE_CHOICE;
            }
            if(choices) { return found; }
        }
        List<String> lines=text.lines().map(String::strip).filter(line->!line.isEmpty()).toList();
        long numbered=lines.stream().filter(line->NUMBERED.matcher(line).matches()).count();
        if(numbered==lines.size()) {
            for(String line:lines) { var m=NUMBERED.matcher(line);m.matches();put(values,Integer.parseInt(m.group(1)),m.group(2).strip(),questions.size()); }
            return values;
        }
        if(numbered>0) { throw problem("Mỗi dòng cần có dạng số câu=đáp án, ví dụ 1=B."); }
        Integer position=replied!=null?replied:open.size()==1?open.get(0):null;
        if(position==null) { throw problem("Đề có "+questions.size()+" câu nên cần số câu ở trước, ví dụ 2=B. Bạn cũng có thể Reply đúng tin của câu đó."); }
        values.put(position,text);
        return values;
    }
    private void put(Map<Integer,String> values,int position,String value,int size) {
        if(position<1 || position>size) { throw problem("Đề chỉ có câu 1 đến câu "+size+", không có câu "+position+"."); }
        if(values.putIfAbsent(position,value)!=null) { throw problem("Câu "+position+" bị lặp."); }
    }
    private Answer answer(QuestionDefinition definition,int position,String value) {
        if(value.length()>2000) { throw problem("Đáp án câu "+position+" quá dài."); }
        var prompt=definition.prompt();
        return switch(definition.type()) {
            case SINGLE_CHOICE -> new Answer(option(value,prompt.options(),position),null,null,null,null,null);
            case TEXT_INPUT -> new Answer(null,english(value,definition,position),null,null,null,null);
            case MATCHING -> throw problem("Câu "+position+": câu nối từ chỉ làm được trên web.");
            case WORD_ASSEMBLY -> new Answer(null,null,order(english(value,definition,position),prompt.tiles(),"hãy nhắn cả từ, dùng đủ các chữ đã cho, mỗi chữ một lần.",position),null,null,null);
            case SENTENCE_ORDER -> new Answer(null,null,order(value,prompt.tiles(),"dùng đủ các mảnh, mỗi mảnh một lần. Nhắn số thứ tự như 3 1 2, hoặc gõ cả câu.",position),null,null,null);
            case ERROR_CORRECTION -> correction(value,definition,position);
            case READING_EVIDENCE -> evidence(value,prompt,position);
            case SELF_RECORDING -> throw problem("Câu "+position+" chỉ làm được trên web.");
        };
    }
    private String option(String value,List<Part> options,int position) {
        String wanted=value.strip().replaceFirst("[.)]$","");
        for(int i=0;i<options.size();i++) { if(TelegramFormat.letter(i).equalsIgnoreCase(wanted)) { return options.get(i).id(); } }
        var same=options.stream().filter(part->key(part.text()).equals(key(value)) && !key(value).isEmpty()).toList();
        if(same.size()==1) { return same.get(0).id(); }
        throw problem("Câu "+position+": chọn một chữ từ A đến "+TelegramFormat.letter(options.size()-1)+".");
    }
    /** Vietnamese typing tools turn "see" into "sê"; ask again instead of marking the answer wrong. */
    private String english(String value,QuestionDefinition definition,int position) {
        if(vietnamese(value) && definition.rules().acceptedText().stream().noneMatch(TelegramAnswers::vietnamese)) {
            throw problem("Câu "+position+": đáp án có dấu tiếng Việt. Tắt bộ gõ tiếng Việt rồi nhắn lại nhé.");
        }
        return value;
    }
    static boolean vietnamese(String value) { return VIETNAMESE.matcher(Normalizer.normalize(value,Normalizer.Form.NFC)).find(); }
    private List<String> order(String value,List<Part> tiles,String guide,int position) {
        List<String> ids=new ArrayList<>();
        for(String token:value.strip().split("[\\s,;]+")) { ids.add(part(token,tiles)); }
        // Single letters never branch, so words of any length can be spelled out.
        boolean slow=tiles.size()>MAX_ASSEMBLED_TILES && tiles.stream().anyMatch(tile->tile.text().length()>1);
        if(ids.contains(null)) { ids=slow?null:assemble(key(value),tiles); }
        if(ids==null || ids.size()!=tiles.size() || new HashSet<>(ids).size()!=ids.size()) {
            throw problem("Câu "+position+": "+guide);
        }
        return ids;
    }
    /** Whether the text is made of exactly the given letters, in any order. */
    static boolean usesAll(String text,List<Part> tiles) {
        return text!=null && Arrays.equals(key(text).chars().sorted().toArray(),key(tiles.stream().map(Part::text).collect(java.util.stream.Collectors.joining())).chars().sorted().toArray());
    }
    /** Finds a tile order that spells the typed text; null when there is none. */
    private List<String> assemble(String text,List<Part> remaining) {
        if(remaining.stream().allMatch(tile->key(tile.text()).isEmpty())) { return text.isEmpty()?remaining.stream().map(Part::id).toList():null; }
        Set<String> tried=new HashSet<>();
        for(Part tile:remaining) {
            String key=key(tile.text());
            if(key.isEmpty() || !text.startsWith(key) || !tried.add(key)) { continue; }
            var rest=assemble(text.substring(key.length()),remaining.stream().filter(other->other!=tile).toList());
            if(rest!=null) { List<String> result=new ArrayList<>();result.add(tile.id());result.addAll(rest);return result; }
        }
        return null;
    }
    private Answer correction(String value,QuestionDefinition definition,int position) {
        var pair=value.contains("|")?value.split("\\|",2):value.strip().split("\\s*(?:->|→|:|\\s)\\s*",2);
        if(pair.length!=2 || pair[0].isBlank() || pair[1].isBlank()) { throw problem("Câu "+position+": nhắn số của phần sai và cách sửa, ví dụ 2 cách sửa."); }
        String segment=part(pair[0].strip().replaceFirst("[.)]$",""),definition.prompt().errorSegments());
        if(segment==null) { throw problem("Câu "+position+": phần sai phải là một số từ 1 đến "+definition.prompt().errorSegments().size()+"."); }
        return new Answer(null,english(pair[1].strip(),definition,position),null,segment,null,null);
    }
    private Answer evidence(String value,QuestionDefinition.Prompt prompt,int position) {
        var pair=Pattern.compile("^([A-Za-z])\\s*[|,;.]?\\s*(\\S+)$").matcher(value.strip());
        if(!pair.matches()) { throw problem("Câu "+position+": nhắn chữ của đáp án và số câu chứng minh, ví dụ B 1."); }
        String option=option(pair.group(1),prompt.options(),position),sentence=part(pair.group(2),prompt.sentences());
        if(sentence==null) { throw problem("Câu "+position+": câu chứng minh phải là một số từ 1 đến "+prompt.sentences().size()+"."); }
        return new Answer(option,null,null,null,sentence,null);
    }
    /** Accepts the stored id (older messages show it), the number shown now, or the full text. */
    private String part(String value,List<Part> parts) {
        for(Part part:parts) { if(part.id().equalsIgnoreCase(value)) { return part.id(); } }
        for(int i=0;i<parts.size();i++) { if(TelegramFormat.number(parts,i).equals(value)) { return parts.get(i).id(); } }
        var same=parts.stream().filter(part->!key(value).isEmpty() && key(part.text()).equals(key(value))).toList();
        return same.size()==1?same.get(0).id():null;
    }
    private static String key(String text) { return text.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]",""); }
    private static LearningProblem problem(String detail) { return LearningProblem.invalid("answer",detail); }
}
