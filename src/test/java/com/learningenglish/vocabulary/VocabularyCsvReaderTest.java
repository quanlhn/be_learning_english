package com.learningenglish.vocabulary;

import java.io.IOException;
import java.io.StringReader;
import java.util.List;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class VocabularyCsvReaderTest {
    private final VocabularyCsvReader reader = new VocabularyCsvReader();

    @Test void retainsFirstRecordEscapedQuotesEmbeddedNewlinesAndEmptyFields() throws Exception {
        var rows = reader.read(new StringReader("\uFEFFword,/ipa/,\"nghĩa, có dấu\",topic,\r\n"
                + "\"a \"\"quote\"\"\",,\"line1\nline2\",topic\r\n\r\nlast,,,topic"));
        assertThat(rows).containsExactly(
                List.of("word", "/ipa/", "nghĩa, có dấu", "topic", ""),
                List.of("a \"quote\"", "", "line1\nline2", "topic"), List.of(), List.of("last", "", "", "topic"));
    }

    @Test void rejectsTruncatedQuotesOrAmbiguousCharactersInsteadOfLosingRecords() {
        for (String csv : List.of("a,\"broken", "a,\"closed\"tail", "a,b\"c")) {
            assertThatThrownBy(() -> reader.read(new StringReader(csv))).isInstanceOf(IOException.class).hasMessageContaining("record 1");
        }
    }
}
