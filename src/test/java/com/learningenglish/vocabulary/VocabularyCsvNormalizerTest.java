package com.learningenglish.vocabulary;

import java.util.List;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class VocabularyCsvNormalizerTest {
    private final VocabularyCsvNormalizer normalizer = new VocabularyCsvNormalizer();

    @Test void joinsKnownSplitTopicsButDoesNotTreatTheTailAsPartOfSpeech() {
        var row = normalizer.normalize("B1", List.of("accident", "/ipa/", "Tai nạn", "sức khỏe", " thuốc và bài tập"), 542);
        assertThat(row.topic()).isEqualTo("sức khỏe, thuốc và bài tập");
        assertThat(row.partOfSpeech()).isEqualTo("unknown");
        assertThat(row.notes()).contains("JOINED_TOPIC_COMMA");
        assertThatThrownBy(() -> normalizer.normalize("B1", List.of("word", "/ipa/", "nghĩa", "topic", "surprise"), 1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void reconstructsHeadwordCommasExtractsPosAndPreservesUsageAnnotations() {
        var row = normalizer.normalize("C1", List.of("health facilities (hospital", " clinic", " dental clinic",
                " health center…) (n)", "", "cơ sở y tế", "Cuộc sống thành thị", ""), 23);
        assertThat(row.headword()).isEqualTo("health facilities (hospital, clinic, dental clinic, health center…)");
        assertThat(row.partOfSpeech()).isEqualTo("noun");
        assertThat(row.meaningVi()).isEqualTo("cơ sở y tế");
        assertThat(row.notes()).contains("JOINED_HEADWORD_COMMAS", "EXTRACTED_POS_MARKER", "MISSING_IPA");
        var usage = normalizer.normalize("C1", List.of("to dabble in (painting", " cooking…)", "", "làm tài tử", "Sở thích", ""), 500);
        assertThat(usage.headword()).isEqualTo("to dabble in (painting, cooking…)");
        assertThat(usage.partOfSpeech()).isEqualTo("unknown");
    }

    @Test void doesNotInventSeparateSensesFromCombinedMeaningsOrAlternatives() {
        var row = normalizer.normalize("B2", List.of("garden", "/ipa/", "(n) vườn(v) làm vườn", "Hobby", "n", " v"), 10);
        assertThat(row.partOfSpeech()).isEqualTo("noun,verb");
        assertThat(row.meaningVi()).isEqualTo("(n) vườn(v) làm vườn");
        assertThat(row.notes()).contains("MULTIPLE_PARTS_OF_SPEECH_REQUIRE_REVIEW");
        var alternatives = normalizer.normalize("B1", List.of("(dark/light/pale)", "/dɑːk/", "/laɪt/", "/peɪl/", "Tối / sáng / nhạt", "Quần áo"), 85);
        assertThat(alternatives.ipa()).isEqualTo("/dɑːk/ | /laɪt/ | /peɪl/");
        assertThat(alternatives.notes()).contains("COMBINED_ALTERNATIVES_REQUIRE_REVIEW");
    }

    @Test void normalizesUnicodeAndWhitespaceWithoutDiscardingMeaningfulCase() {
        var row = normalizer.normalize("B1", List.of(" Polish ", "/ipa/", "Tiếng Ba Lan", "  Ngôn\u00a0ngữ  "), 1);
        assertThat(row.headword()).isEqualTo("Polish");
        assertThat(row.meaningVi()).isEqualTo("Tiếng Ba Lan");
        assertThat(row.topic()).isEqualTo("Ngôn ngữ");
        assertThat(VocabularyCsvNormalizer.lookup(row.headword())).isEqualTo("polish");
        assertThat(normalizer.normalize("B2", List.of(), 254)).isNull();
    }
}
