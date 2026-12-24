package com.learningenglish.telegram;

import java.util.*;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * One sendMessage call, or an edit of its buttons: Telegram HTML, optional inline buttons and the question it shows.
 * A long question takes several messages; all but the last, which has the buttons, are "continued".
 * telegram_outgoing.content keeps it as marked JSON; rows without the mark hold bare text from older versions.
 */
public record TelegramMessage(String html,List<List<Button>> buttons,Integer position,boolean continued,Map<UUID,Integer> reminded) {
    private static final String MARK="tg1:";
    private static final ObjectMapper MAPPER=new ObjectMapper();
    /** callback_data may hold at most 64 bytes. */
    public record Button(String label,String data) { }
    private record Stored(Integer position,Boolean continued,Map<String,Object> body,@JsonInclude(JsonInclude.Include.NON_EMPTY) Map<UUID,Integer> reminded) { }
    public TelegramMessage { buttons=buttons==null?List.of():List.copyOf(buttons); }
    TelegramMessage(String html,List<List<Button>> buttons,Integer position,boolean continued) { this(html,buttons,position,continued,Map.of()); }
    TelegramMessage(String html,List<List<Button>> buttons,Integer position) { this(html,buttons,position,false); }
    static TelegramMessage html(String html) { return new TelegramMessage(html,List.of(),null); }
    static TelegramMessage text(String text) { return html(TelegramHtml.escape(text)); }
    String stored() {
        Map<String,Object> body=new LinkedHashMap<>();
        body.put("text",html);body.put("parse_mode","HTML");body.put("link_preview_options",Map.of("is_disabled",true));
        if(!buttons.isEmpty()) { body.put("reply_markup",markup(buttons)); }
        return store(new Stored(position,continued,body,reminded));
    }
    /** Stored editMessageReplyMarkup call: new buttons for a message that is already in the chat. */
    static String edit(long message,List<List<Button>> buttons) { return store(new Stored(null,null,Map.of("message_id",message,"reply_markup",markup(buttons)),null)); }
    private static Map<String,Object> markup(List<List<Button>> buttons) {
        return Map.of("inline_keyboard",buttons.stream().map(row->row.stream().map(button->Map.of("text",button.label(),"callback_data",button.data())).toList()).toList());
    }
    private static String store(Stored message) {
        try { return MARK+MAPPER.writeValueAsString(message); }
        catch(JsonProcessingException impossible) { throw new IllegalStateException("Cannot store Telegram message."); }
    }
    /** Bot API fields of a stored message, without the chat. */
    static Map<String,Object> body(String stored) { return stored.startsWith(MARK)?read(stored).body():Map.of("text",stored); }
    static Integer position(String stored) { return stored.startsWith(MARK)?read(stored).position():null; }
    static boolean continued(String stored) { return stored.startsWith(MARK) && Boolean.TRUE.equals(read(stored).continued()); }
    /** Lessons named by a reminder, with the number of questions it calls unanswered; empty for other messages. */
    static Map<UUID,Integer> reminded(String stored) { var lessons=stored.startsWith(MARK)?read(stored).reminded():null;return lessons==null?Map.of():lessons; }
    private static Stored read(String stored) {
        try { return MAPPER.readValue(stored.substring(MARK.length()),Stored.class); }
        catch(JsonProcessingException invalid) { throw new IllegalStateException("Cannot read stored Telegram message."); }
    }
}
