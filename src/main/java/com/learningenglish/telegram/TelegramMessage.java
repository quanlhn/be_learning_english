package com.learningenglish.telegram;

import java.util.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * One sendMessage call: Telegram HTML, optional inline buttons and the question it shows.
 * A long question takes several messages; all but the last, which has the buttons, are "continued".
 * telegram_outgoing.content keeps it as marked JSON; rows without the mark hold bare text from older versions.
 */
public record TelegramMessage(String html,List<List<Button>> buttons,Integer position,boolean continued) {
    private static final String MARK="tg1:";
    private static final ObjectMapper MAPPER=new ObjectMapper();
    /** callback_data may hold at most 64 bytes. */
    public record Button(String label,String data) { }
    private record Stored(Integer position,Boolean continued,Map<String,Object> body) { }
    public TelegramMessage { buttons=buttons==null?List.of():List.copyOf(buttons); }
    TelegramMessage(String html,List<List<Button>> buttons,Integer position) { this(html,buttons,position,false); }
    static TelegramMessage html(String html) { return new TelegramMessage(html,List.of(),null); }
    static TelegramMessage text(String text) { return html(TelegramHtml.escape(text)); }
    String stored() {
        Map<String,Object> body=new LinkedHashMap<>();
        body.put("text",html);body.put("parse_mode","HTML");body.put("link_preview_options",Map.of("is_disabled",true));
        if(!buttons.isEmpty()) {
            body.put("reply_markup",Map.of("inline_keyboard",buttons.stream().map(row->row.stream()
                    .map(button->Map.of("text",button.label(),"callback_data",button.data())).toList()).toList()));
        }
        try { return MARK+MAPPER.writeValueAsString(new Stored(position,continued,body)); }
        catch(JsonProcessingException impossible) { throw new IllegalStateException("Cannot store Telegram message."); }
    }
    /** Bot API fields of a stored message, without the chat. */
    static Map<String,Object> body(String stored) { return stored.startsWith(MARK)?read(stored).body():Map.of("text",stored); }
    static Integer position(String stored) { return stored.startsWith(MARK)?read(stored).position():null; }
    static boolean continued(String stored) { return stored.startsWith(MARK) && Boolean.TRUE.equals(read(stored).continued()); }
    private static Stored read(String stored) {
        try { return MAPPER.readValue(stored.substring(MARK.length()),Stored.class); }
        catch(JsonProcessingException invalid) { throw new IllegalStateException("Cannot read stored Telegram message."); }
    }
}
