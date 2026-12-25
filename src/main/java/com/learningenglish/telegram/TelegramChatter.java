package com.learningenglish.telegram;

import java.util.*;
import java.util.regex.Pattern;
import com.learningenglish.learning.*;

/**
 * Chat that must not be graded as an answer by accident. The rules never look at the answer key:
 * refusing only wrong answers would tell the learner which ones are wrong.
 */
final class TelegramChatter {
    private TelegramChatter() { }
    // "no" and "yes" stay out: they are plausible answers.
    private static final Pattern SMALL_TALK=Pattern.compile("(?:(?:u|ok|oke|okay|okie|oki|okela|hi|hello|helo|hey|alo|thanks?|thank you|tks|thks|thx|cam on|vang|da|uh|um|uhm|uk"
            +"|xin chao|chao|bye|haha|hihi|hehe)(?: (?:ban|bot|nhe|nha|a|you|nhieu|em|anh|chi|so much|very much))* ?)+");
    private static final Pattern ENGLISH_CHAT=Pattern.compile("(?:i (?:do not|don t|dont) (?:know|understand)|idk|dunno|no idea|skip|next|hint|sorry|wait|lol|good (?:night|morning|afternoon|evening)|see you)(?: (?:bot|please|pls))?");
    /** Vietnamese typed without accents: every word is on one of these lists and at least one is on the first. */
    private static final Set<String> VIETNAMESE=words("khong ko kg khg hok hong biet kho qua chiu bo tiep cho minh tui cau khac dap goi chua sai roi lam oi gui lai xin loi ngu ngon nhe nhi giup voi hieu nghi nua thoi gio nay ngay nhieu buon bai hoc de tra xem doi chut lat hoi duoc dc vay nao gi viet tieng sao luon cung dang muon");
    private static final Set<String> EITHER=words("met ban k an la y mai sau bot em anh chi on tam the may do no toi ta di dung con co lam nha a ti ty hom ma va va thi se da vang uh um u ok nhu can hay het ai den toi mot hai ba");
    /** The longest answer to a gap in the question banks has three words. */
    private static final int GAP_WORDS=4;
    private static final Map<String,String> COMMANDS=Map.ofEntries(Map.entry("hoc","/hoc"),Map.entry("on","/on"),Map.entry("de","/de"),Map.entry("thongke","/thongke"),Map.entry("thong ke","/thongke"),
            Map.entry("lich","/lich"),Map.entry("tamdung","/tamdung"),Map.entry("tam dung","/tamdung"),Map.entry("tieptuc","/tieptuc"),Map.entry("tiep tuc","/tieptuc"),Map.entry("start","/help"),Map.entry("help","/help"));
    /** English words that learners also type to fill a gap, most of all the preposition "on". */
    private static final Set<String> ENGLISH=Set.of("on","start","help");

    /** @param only the one question still open, or null when several are */
    static Optional<String> hint(String text,QuestionDefinition only) {
        // "help" is an answer when these are the letters to arrange. Every order counts, so nothing is said about the right one.
        if(only!=null && only.type()==QuestionType.WORD_ASSEMBLY && TelegramAnswers.usesAll(text,only.prompt().tiles())) { return Optional.empty(); }
        return hint(text,only!=null && only.type()==QuestionType.TEXT_INPUT);
    }
    /**
     * What to tell the learner instead of grading; empty for a normal answer.
     * @param gap the open question asks for typed English words
     */
    static Optional<String> hint(String text,boolean gap) {
        if(text==null || text.isBlank()) { return Optional.empty(); }
        String plain=TelegramCommand.plain(text).replaceAll("[^\\p{L}\\p{N}]+"," ").strip();
        if(plain.isEmpty() || SMALL_TALK.matcher(plain).matches()) { return Optional.of("Bot chưa tính tin này là đáp án."); }
        if(ENGLISH_CHAT.matcher(plain).matches()) { return Optional.of("Bot chưa tính tin này là đáp án."); }
        String command=COMMANDS.get(plain);
        if(command==null) {
            for(String name:List.of("hoc","on")) {
                if(plain.startsWith(name+" ") && new TelegramCommand(TelegramCommand.Name.HOC,plain.substring(name.length()+1)).options().isPresent()) { command="/"+plain;break; }
            }
        } else if(gap && ENGLISH.contains(plain) && !TelegramAnswers.vietnamese(text)) { return Optional.empty(); }
        if(command!=null) { return Optional.of("Bot chưa tính tin này là đáp án. Muốn dùng lệnh thì gõ "+command+"."); }
        var words=List.of(plain.split(" "));
        if(words.stream().anyMatch(VIETNAMESE::contains) && words.stream().allMatch(word->VIETNAMESE.contains(word) || EITHER.contains(word))) { return Optional.of("Bot chưa tính tin này là đáp án."); }
        // "1=..." says plainly that it is an answer.
        if(!gap || text.strip().matches("(?s)\\d{1,2}\\s*=.*")) { return Optional.empty(); }
        if(TelegramAnswers.vietnamese(text)) { return Optional.of("Bot chưa tính tin này là đáp án vì có dấu tiếng Việt. Tắt bộ gõ tiếng Việt khi nhắn đáp án nhé."); }
        return text.contains("?") || text.strip().split("\\s+").length>GAP_WORDS?Optional.of("Bot chưa tính tin này là đáp án."):Optional.empty();
    }
    private static Set<String> words(String list) { return new HashSet<>(List.of(list.split(" "))); }
}
