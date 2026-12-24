package com.learningenglish.telegram;

import java.util.*;
import com.learningenglish.dictionary.*;
import com.learningenglish.dictionary.DictionaryDtos.*;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/** /dict lists words as buttons; a tap shows the word. */
class TelegramDictionaryIT extends TelegramBotSupport {
    @MockitoBean DictionaryService dictionary;
    private static Item item(String word) { return new Item(UUID.randomUUID(), word, "word", List.of("noun"), null, "B1", "nghĩa", "d"); }

    @Test void listsMatchesInOrderAndATapShowsTheEntry() {
        var items = new ArrayList<Item>(List.of(item("bar"), item("bare"), item("a word far too long to share a row")));
        for (int i = items.size(); i < 20; i++) { items.add(item("bar" + i)); }
        when(dictionary.search("bar", Kind.ALL, 20)).thenReturn(new Search("bar", items));
        assertThat(say("/dict bar")).singleElement().asString().contains("Tra cứu: bar", "20 kết quả");
        String content = sent().get(sent().size() - 1).getContent();
        int last = -1;
        for (Item item : items) {
            int at = content.indexOf("w:" + TelegramFormat.shortId(item.id()));
            assertThat(at).as(item.headword()).isGreaterThan(last); last = at;
        }
        UUID id = items.get(0).id();
        when(dictionary.find(id)).thenReturn(Optional.of(new Entry(id, "bar", "/bɑː/", "/bɑːr/", List.of(new Sense(UUID.randomUUID(), "word", "noun", "A2", "/bɑː/", "/bɑːr/", "quán <rượu>", "a place",
                "We met in a bar.", null, List.of(), List.of(), List.of("pub"), List.of(), List.of(), null)), List.of(new Related(UUID.randomUUID(), "raise the bar", "idiom", "nâng chuẩn")))));
        assertThat(updates.process(tap(user, "w:" + TelegramFormat.shortId(id))).text()).isNull(); worker.flush();
        assertThat(texts()).last().asString().contains("<b>bar</b>", "danh từ", "quán &lt;rượu&gt;", "[A2]", "We met in a bar.", "Đồng nghĩa: pub", "raise the bar: nâng chuẩn");
    }

    @Test void explainsAnEmptyOrUnknownWord() {
        assertThat(say("/dict")).singleElement().asString().contains("/dict bar");
        when(dictionary.search("zzz", Kind.ALL, 20)).thenReturn(new Search("zzz", List.of()));
        assertThat(say("/dict zzz")).singleElement().asString().contains("Không tìm thấy");
        verify(dictionary, never()).find(any());
    }
    private static UUID any() { return org.mockito.ArgumentMatchers.any(); }
}
