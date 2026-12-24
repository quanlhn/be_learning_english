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
                Arguments.of(LearningFixtures.matching(), answer(null, null, List.of("b", "a"), null, null, null)),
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
                Arguments.of(LearningFixtures.matching(), answer(null, null, List.of("b", "b"), null, null, null)),
                Arguments.of(LearningFixtures.matching(), answer(null, null, List.of("2", "1"), null, null, null)),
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
    void matchingWithTwoMeaningsSwappedIsWrong() {
        assertThat(grader.grade(LearningFixtures.matching(), answer(null, null, List.of("a", "b"), null, null, null)).correct()).isFalse();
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

    @Test
    void identicalTilesAreInterchangeable() {
        var tiles = List.of(new QuestionDefinition.Part("t1", "you"), new QuestionDefinition.Part("t2", "win"),
                new QuestionDefinition.Part("t3", "you"), new QuestionDefinition.Part("t4", "if"), new QuestionDefinition.Part("t5", "try"));
        var definition = new QuestionDefinition(QuestionType.SENTENCE_ORDER, LearningFixtures.prompt("Order.", null, tiles, null, null, null),
                new QuestionDefinition.Rules(List.of("you win if you try"), null, List.of(List.of("t1", "t2", "t4", "t3", "t5")), null, null, false, true), "Explanation.", null, null);
        assertThat(grader.grade(definition, answer(null, null, List.of("t3", "t2", "t4", "t1", "t5"), null, null, null)).correct()).isTrue();
        assertThat(grader.grade(definition, answer(null, null, List.of("t2", "t1", "t4", "t3", "t5"), null, null, null)).correct()).isFalse();
    }

    @Test
    void phoneApostrophesMatchTypedOnes() {
        var definition = new QuestionDefinition(QuestionType.TEXT_INPUT, LearningFixtures.prompt("I ___ go.", null, null, null, null, null),
                new QuestionDefinition.Rules(List.of("won't"), null, null, null, null, false, true), "Explanation.", null, null);
        assertThat(grader.grade(definition, answer(null, "won\u2019t", null, null, null, null)).correct()).isTrue();
    }
}
