package com.learningenglish.telegram;

import java.util.*;
import java.util.regex.Pattern;

/** Telegram HTML helpers. Every rendered line closes its own tags, so a message may be cut at any line break. */
final class TelegramHtml {
    /** Telegram allows 4096 characters after parsing; counting the markup too keeps a safe margin. */
    static final int LIMIT=3800;
    private static final Pattern TOKEN=Pattern.compile("<[^>]*>|\\s+|(?:&[a-z]+;|[^<&\\s]){1,200}|[<&]");
    private TelegramHtml() { }
    static String escape(String text) { return text==null?"":text.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;"); }
    /** Escapes the text and wraps each of its lines separately. */
    static String wrap(String tag,String text) {
        return String.join("\n",Arrays.stream(text.strip().split("\\R")).map(line->line.isBlank()?"":"<"+tag+">"+escape(line.strip())+"</"+tag+">").toList());
    }
    static List<String> split(String html) {
        List<String> result=new ArrayList<>();StringBuilder part=new StringBuilder();
        for(String line:html.strip().split("\n",-1)) {
            for(String piece:line.length()<=LIMIT?List.of(line):pieces(line)) {
                if(!part.isEmpty() && part.length()+piece.length()+1>LIMIT) { add(result,part);part.setLength(0); }
                if(!part.isEmpty()) { part.append('\n'); }
                part.append(piece);
            }
        }
        add(result,part);
        return List.copyOf(result);
    }
    private static void add(List<String> result,StringBuilder part) { if(!part.toString().isBlank()) { result.add(part.toString().strip()); } }
    /** Cuts one long line between tokens, closing open tags and reopening them in the next piece. */
    private static List<String> pieces(String line) {
        List<String> result=new ArrayList<>();Deque<String> open=new ArrayDeque<>();StringBuilder part=new StringBuilder();
        var token=TOKEN.matcher(line);
        while(token.find()) {
            String value=token.group();
            if(part.length()+value.length()+closing(open).length()>LIMIT) {
                result.add(part+closing(open));part.setLength(0);
                open.descendingIterator().forEachRemaining(part::append);
            }
            part.append(value);
            if(value.startsWith("</")) { open.poll(); } else if(value.length()>1 && value.startsWith("<")) { open.push(value); }
        }
        result.add(part+closing(open));
        return result;
    }
    private static String closing(Deque<String> open) {
        StringBuilder result=new StringBuilder();
        for(String tag:open) { result.append("</").append(tag.substring(1).split("[\\s>]")[0]).append('>'); }
        return result.toString();
    }
}
