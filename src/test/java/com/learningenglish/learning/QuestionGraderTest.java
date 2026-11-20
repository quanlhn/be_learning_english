package com.learningenglish.learning;

import java.util.List;
import java.util.stream.Stream;
import com.learningenglish.learning.LearningDtos.Answer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QuestionGraderTest {
    private final QuestionGrader grader = new QuestionGrader();

    static Stream<Arguments> approvedAnswers() {
        return Stream.of(
                Arguments.of(LearningFixtures.choice(), answer("a", null, null, null, null, null)),
                Arguments.of(LearningFixtures.listening(), answer("a", null, null, null, null, null)),
                Arguments.of(LearningFixtures.word(), answer(null, null, List.of("s", "t", "u", "d", "y"), null, null, null)),
                Arguments.of(LearningFixtures.text(), answer(null, "  MAKE.  ", null, null, null, null)),
                Arguments.of(LearningFixtures.order(), answer(null, null, List.of("train", "left", "before", "arrived"), null, null, null)),
                Arguments.of(LearningFixtures.order(), answer(null, null, List.of("before", "arrived", "train", "left"), null, null, null)),
                Arguments.of(LearningFixtures.correction(), answer(null, "for", null, "since", null, null)),
                Arguments.of(LearningFixtures.evidence(), answer("a", null, null, null, "s1", null)));
    }

    @ParameterizedTest
    @MethodSource("approvedAnswers")
    void acceptsOnlyTheApprovedMeaningTextPermutationOrEvidence(QuestionDefinition definition, Answer answer) {
        assertThat(grader.grade(definition, answer).correct()).isTrue();
    }

    static Stream<Arguments> incompleteAnswers() {
        return Stream.of(
                Arguments.of(LearningFixtures.choice(), answer(null, null, null, null, null, null)),
                Arguments.of(LearningFixtures.choice(), answer("unknown", null, null, null, null, null)),
                Arguments.of(LearningFixtures.choice(), answer("a", "spoofed answer", null, null, null, null)),
                Arguments.of(LearningFixtures.word(), answer(null, null, List.of("s", "t", "u", "d"), null, null, null)),
                Arguments.of(LearningFixtures.word(), answer(null, null, List.of("s", "s", "u", "d", "y"), null, null, null)),
                Arguments.of(LearningFixtures.evidence(), answer("a", null, null, null, null, null)),
                Arguments.of(LearningFixtures.text(), answer(null, " ", null, null, null, null)),
                Arguments.of(LearningFixtures.recording(), answer(null, null, null, null, null, null)));
    }

    @ParameterizedTest
    @MethodSource("incompleteAnswers")
    void invalidOrIncompleteInteractionIsNotScored(QuestionDefinition definition, Answer answer) {
        assertThatThrownBy(() -> grader.grade(definition, answer)).isInstanceOf(LearningProblem.class)
                .extracting("code").isEqualTo("INVALID_ANSWER");
    }

    @Test
    void rightReadingOptionWithWrongEvidenceFailsAndIdentifiesTheWrongPart() {
        var grade = grader.grade(LearningFixtures.evidence(), answer("a", null, null, null, "s2", null));
        assertThat(grade.correct()).isFalse();
        assertThat(grade.answerCorrect()).isTrue();
        assertThat(grade.evidenceCorrect()).isFalse();
    }

    @Test
    void correctionNeedsBothTheCorrectSegmentAndReplacement() {
        var grade = grader.grade(LearningFixtures.correction(), answer(null, "for", null, "verb", null, null));
        assertThat(grade.correct()).isFalse();
        assertThat(grade.segmentCorrect()).isFalse();
        assertThat(grade.answerCorrect()).isTrue();
    }

    @Test
    void unapprovedButCompleteSentenceOrderIsWrong() {
        assertThat(grader.grade(LearningFixtures.order(), answer(null, null,
                List.of("left", "train", "before", "arrived"), null, null, null)).correct()).isFalse();
    }

    @Test
    void completedAndSkippedRecordingAreUngraded() {
        for (ActivityStatus status : ActivityStatus.values()) {
            var grade = grader.grade(LearningFixtures.recording(), answer(null, null, null, null, null, status));
            assertThat(grade.graded()).isFalse();
            assertThat(grade.correct()).isNull();
        }
    }

    @Test
    void normalizationRespectsExplicitCaseAndPunctuationRules() {
        var base = LearningFixtures.text();
        var strict = new QuestionDefinition(base.type(), base.prompt(),
                new QuestionDefinition.Rules(List.of("make"), null, null, null, null, true, false),
                base.explanation(), base.example(), null);
        assertThat(grader.grade(strict, answer(null, "MAKE", null, null, null, null)).correct()).isFalse();
        assertThat(grader.grade(strict, answer(null, "make.", null, null, null, null)).correct()).isFalse();
    }

    static Answer answer(String option, String text, List<String> tiles, String segment, String evidence, ActivityStatus status) {
        return new Answer(option, text, tiles, segment, evidence, status);
    }
}
