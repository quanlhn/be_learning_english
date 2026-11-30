package com.learningenglish.vocabulary;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import com.learningenglish.account.EnglishLevel;
import com.learningenglish.vocabulary.VocabularyLessonGenerator.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class VocabularyLessonGeneratorTest {
    private final VocabularyLessonGenerator generator = new VocabularyLessonGenerator();
    private final UUID topic = UUID.randomUUID();

    @Test void deterministicChoicesHaveExactlyOneKeyAndRespectCountAndLessonSize() {
        var words = words();
        var specification = new Specification(EnglishLevel.B1, topic, 5, 2);
        var first = generator.plan(specification, words);
        var reversed = new ArrayList<>(words); java.util.Collections.reverse(reversed);
        assertThat(generator.plan(specification, reversed)).isEqualTo(first);
        assertThat(first.questionCount()).isEqualTo(5);
        assertThat(first.lessons()).extracting(lesson -> lesson.questions().size()).containsExactly(2, 2, 1);
        first.lessons().stream().flatMap(lesson -> lesson.questions().stream()).forEach(question -> {
            assertThat(question.definition().prompt().options()).hasSize(4);
            assertThat(question.definition().rules().correctOptionIds()).hasSize(1);
            assertThat(question.distractors()).allMatch(word -> word.topicId().equals(topic) && word.partOfSpeech().equals("noun"));
            assertThat(question.reviewFlags()).contains("UNREVIEWED_SOURCE", "SOURCE_LICENSE_REVIEW_REQUIRED");
        });
    }

    @Test void excludesOtherKnownMeaningsOfTheSameHeadwordAndOverlappingTranslations() {
        Word target = word("bank", "ngân hàng", "noun", topic);
        var words = new ArrayList<>(words()); words.add(target);
        words.add(new Word(UUID.randomUUID(), UUID.randomUUID(), target.entryId(), UUID.randomUUID(), "Nature", EnglishLevel.C1,
                "bank", "noun", "bờ sông", "DRAFT", List.of()));
        words.add(word("shore", "bờ sông", "noun", topic));
        words.add(word("lender", "ngân hàng, nhà cho vay", "noun", topic));
        var plan = generator.plan(new Specification(EnglishLevel.B1, topic, 50, 50), words);
        var bank = plan.lessons().stream().flatMap(lesson -> lesson.questions().stream()).filter(q -> q.target().contextId().equals(target.contextId())).findFirst().orElseThrow();
        assertThat(bank.distractors()).noneMatch(w -> List.of("bank", "shore", "lender").contains(w.headword()));
    }

    @Test void reportsAmbiguousSourcesAndInsufficientSamePosPoolsWithoutInventingExamples() {
        var words = new ArrayList<>(words());
        Word ambiguous = word("rest", "nghỉ ngơi", "noun,verb", topic);
        Word alone = word("red", "đỏ", "adjective", topic);
        words.add(ambiguous); words.add(alone);
        words.add(word("dark/light/pale", "Tối / sáng / nhạt", "unknown", topic));
        var plan = generator.plan(new Specification(EnglishLevel.B1, topic, 50, 50), words);
        assertThat(plan.skipped()).contains(new Skipped(ambiguous.contextId(), "AMBIGUOUS_SOURCE_STRUCTURE"),
                new Skipped(alone.contextId(), "INSUFFICIENT_DISTINCT_DISTRACTORS"));
        assertThat(plan.lessons().stream().flatMap(l -> l.questions().stream())).allMatch(q -> q.definition().example() == null && q.definition().prompt().audioUrl() == null);
        assertThat(generator.plan(new Specification(EnglishLevel.C2, null, 10, 10), words).questionCount()).isZero();
    }

    @Test void validatesBoundsAndRejectsUnexpectedOrDuplicateCliFlags() {
        assertThatThrownBy(() -> new Specification(EnglishLevel.B1, null, 0, 10)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Specification(EnglishLevel.B1, null, 10, 51)).isInstanceOf(IllegalArgumentException.class);
        for (String[] arguments : List.of(new String[] {"preview", "--publish"}, new String[] {"preview", "--limit"},
                new String[] {"preview", "--limit", "2", "--limit", "3"})) {
            assertThatThrownBy(() -> VocabularyLessonGenerationCommand.parse(arguments[0], arguments)).isInstanceOf(IllegalArgumentException.class);
        }
        assertThat(VocabularyLessonGenerationCommand.parse("preview", new String[] {"preview", "--level", "B2", "--migrate"}))
                .containsEntry("level", "B2").containsEntry("migrate", "true");
    }

    private List<Word> words() {
        return List.of(word("backpack", "Ba lô", "noun", topic), word("belt", "Thắt lưng", "noun", topic),
                word("bracelet", "Vòng tay", "noun", topic), word("button", "Nút áo", "noun", topic),
                word("cap", "Mũ lưỡi trai", "noun", topic), word("coat", "Áo khoác", "noun", topic));
    }
    private Word word(String word, String meaning, String pos, UUID topicId) {
        return new Word(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), topicId, "Clothing", EnglishLevel.B1,
                word, pos, meaning, "DRAFT", List.of());
    }
}
