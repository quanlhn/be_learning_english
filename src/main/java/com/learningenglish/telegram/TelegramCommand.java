package com.learningenglish.telegram;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;
import com.learningenglish.account.*;

/** A slash command typed in the private chat. IPA answers such as /meɪd/ are not commands. */
record TelegramCommand(Name name,String argument) {
    enum Name { START, HOC, ON, DE, THONGKE, LICH, TAMDUNG, TIEPTUC, DICT, HELP, UNKNOWN }
    /** Filters after /hoc or /on; null means the learner did not choose one. */
    record Options(StudyArea area,EnglishLevel level,Integer count) { static final Options NONE=new Options(null,null,null); }
    private static final Pattern COMMAND=Pattern.compile("^/([A-Za-z_]{1,32})(?:@[A-Za-z0-9_]+)?(?:\\s+(.*))?$",Pattern.DOTALL);
    private static final Map<String,StudyArea> AREAS=Map.of("tuvung",StudyArea.VOCABULARY,"nguphap",StudyArea.GRAMMAR,
            "phatam",StudyArea.PRONUNCIATION,"doc",StudyArea.READING,"nghe",StudyArea.LISTENING);
    static Optional<TelegramCommand> parse(String text) {
        if(text==null) { return Optional.empty(); }
        var matcher=COMMAND.matcher(text.strip());
        if(!matcher.matches()) { return Optional.empty(); }
        String word=matcher.group(1).toUpperCase(Locale.ROOT);
        Name name=Arrays.stream(Name.values()).filter(value->value.name().equals(word)).findFirst().orElse(Name.UNKNOWN);
        return Optional.of(new TelegramCommand(name,matcher.group(2)==null?"":matcher.group(2).strip()));
    }
    /** Lower case, without accents or repeated spaces. */
    static String plain(String text) {
        return Normalizer.normalize(text.toLowerCase(Locale.ROOT).replace('đ','d'),Normalizer.Form.NFD).replaceAll("\\p{M}","").replaceAll("\\s+"," ").strip();
    }
    /** Accepts "ngữ pháp c1 3" in any order, with or without accents; empty when a word is not understood. */
    Optional<Options> options() {
        String rest=plain(argument);
        StudyArea area=null;EnglishLevel level=null;Integer count=null;
        for(var entry:AREAS.entrySet()) {
            String spaced=entry.getKey().replace("tuvung","tu ?vung").replace("nguphap","ngu ?phap").replace("phatam","phat ?am");
            String next=rest.replaceFirst("\\b"+spaced+"\\b"," ");
            if(!next.equals(rest)) { if(area!=null) { return Optional.empty(); } area=entry.getValue();rest=next; }
        }
        for(String word:rest.strip().split("\\s+")) {
            if(word.isEmpty() || word.equals("cau")) { continue; }
            if(level==null && word.matches("b1|b2|c1|c2")) { level=EnglishLevel.valueOf(word.toUpperCase(Locale.ROOT)); }
            else if(count==null && word.matches("[1-9]|10")) { count=Integer.valueOf(word); }
            else { return Optional.empty(); }
        }
        return Optional.of(new Options(area,level,count));
    }
}
