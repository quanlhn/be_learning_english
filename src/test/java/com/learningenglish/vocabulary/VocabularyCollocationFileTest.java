package com.learningenglish.vocabulary;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.*;

class VocabularyCollocationFileTest {
    private static final String HEADER = "\"source_no\",\"headword\",\"word_1\",\"pos_1\",\"word_2\",\"pos_2\",\"phrase_pos\",\"pattern\",\"source_key\",\"license_code\"\r\n";
    private static final String FIRST = "\"1\",\"conduct a study\",\"conduct\",\"verb\",\"study\",\"noun\",\"verb\",\"\",\"acl\",\"UNVERIFIED\"\r\n";
    @TempDir Path directory;

    @Test void readsRowsAndTurnsAnEmptyPatternIntoNull() throws Exception {
        var file = read(HEADER + FIRST
                + "\"3\",\"closely related\",\"closely\",\"adverb\",\"related\",\"past_participle\",\"adjective\",\"closely related (to)\",\"acl\",\"UNVERIFIED\"\r\n");
        assertThat(file.sourceKey()).isEqualTo("acl");
        assertThat(file.licenseCode()).isEqualTo("UNVERIFIED");
        assertThat(file.rows()).containsExactly(
                new VocabularyCollocationFile.Row(1, "conduct a study", "conduct", "verb", "study", "noun", "verb", null),
                new VocabularyCollocationFile.Row(3, "closely related", "closely", "adverb", "related", "past_participle", "adjective", "closely related (to)"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "2,,conduct,verb,test,noun,verb,,acl,UNVERIFIED",
            "0,conduct a test,conduct,verb,test,noun,verb,,acl,UNVERIFIED",
            "1,conduct a test,conduct,verb,test,noun,verb,,acl,UNVERIFIED",
            "2,conduct a study,conduct,verb,study,noun,verb,,acl,UNVERIFIED",
            "2,conduct (a) test,conduct,verb,test,noun,verb,,acl,UNVERIFIED",
            "2,conduct  a test,conduct,verb,test,noun,verb,,acl,UNVERIFIED",
            "2,conduct a test,conduct,v,test,noun,verb,,acl,UNVERIFIED",
            "2,conduct a test,conduct,verb,test,noun,vpp,,acl,UNVERIFIED",
            "2,conduct a test,conduct,verb,test,noun,verb,,other,UNVERIFIED",
            "2,conduct a test,conduct,verb,test,noun,verb,,acl"})
    void rejectsInvalidSecondRow(String row) {
        assertThatThrownBy(() -> read(HEADER + FIRST + row + "\r\n")).isInstanceOf(IOException.class).hasMessageContaining("record 3");
    }

    @Test void rejectsMissingHeaderAndEmptyFile() {
        assertThatThrownBy(() -> read(FIRST + FIRST)).isInstanceOf(IOException.class).hasMessageContaining("header");
        assertThatThrownBy(() -> read(HEADER)).isInstanceOf(IOException.class).hasMessageContaining("header");
    }

    private VocabularyCollocationFile read(String text) throws IOException {
        return VocabularyCollocationFile.read(Files.writeString(directory.resolve("input.csv"), text));
    }
}
