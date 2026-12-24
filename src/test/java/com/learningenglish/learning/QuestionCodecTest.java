package com.learningenglish.learning;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.learningenglish.account.EnglishLevel;
import com.learningenglish.account.StudyArea;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QuestionCodecTest {
    private final ObjectMapper mapper = new ObjectMapper();
    private final QuestionCodec codec = new QuestionCodec(mapper);

    @Test
    void rejectsDraftOrMalformedPrivateDefinitions() throws Exception {
        assertUnavailable(new QuestionVersion("draft", 1, StudyArea.VOCABULARY, EnglishLevel.B2, "k", "K", false,
                mapper.writeValueAsString(LearningFixtures.choice())));
        assertUnavailable(new QuestionVersion("broken", 1, StudyArea.VOCABULARY, EnglishLevel.B2, "k", "K", true, "{}"));
    }

    @Test
    void listeningMustProvideMediaAndPostSubmissionTranscript() throws Exception {
        var base = LearningFixtures.listening();
        var missingTranscript = new QuestionDefinition(base.type(), base.prompt(), base.rules(), base.explanation(), null, null);
        assertUnavailable(new QuestionVersion("listening", 1, StudyArea.LISTENING, EnglishLevel.B2, "k", "K", true,
                mapper.writeValueAsString(missingTranscript)));
    }

    @Test
    void ruleCannotAcceptNonexistentOptionOrUnsafeMediaScheme() throws Exception {
        var base = LearningFixtures.choice();
        var wrongKey = new QuestionDefinition(base.type(), base.prompt(), new QuestionDefinition.Rules(null,
                java.util.List.of("nonexistent"), null, null, null, false, false), base.explanation(), null, null);
        assertUnavailable(new QuestionVersion("wrong-key", 1, StudyArea.VOCABULARY, EnglishLevel.B2, "k", "K", true,
                mapper.writeValueAsString(wrongKey)));
        var p = base.prompt();
        var unsafe = new QuestionDefinition(base.type(), new QuestionDefinition.Prompt(p.instruction(), p.text(), p.context(),
                p.options(), null, null, null, "javascript:alert(1)"), base.rules(), base.explanation(), null, null);
        assertUnavailable(new QuestionVersion("unsafe", 1, StudyArea.VOCABULARY, EnglishLevel.B2, "k", "K", true,
                mapper.writeValueAsString(unsafe)));
    }

    @Test
    void matchingNeedsOneDistinctMeaningForEveryWord() throws Exception {
        var base = LearningFixtures.matching();
        assertThatCode(() -> codec.question(version(StudyArea.VOCABULARY, base))).doesNotThrowAnyException();
        assertUnavailable(version(StudyArea.GRAMMAR, base));
        var p = base.prompt();
        var repeated = java.util.List.of(new QuestionDefinition.Part("a", "con chó"), new QuestionDefinition.Part("b", "con chó"));
        assertUnavailable(version(StudyArea.VOCABULARY, new QuestionDefinition(base.type(), new QuestionDefinition.Prompt(p.instruction(), p.text(),
                p.context(), repeated, p.tiles(), null, null, null), base.rules(), base.explanation(), null, null)));
        var wordsInsteadOfMeanings = new QuestionDefinition.Rules(null, null, java.util.List.of(java.util.List.of("1", "2")), null, null, false, false);
        assertUnavailable(version(StudyArea.VOCABULARY, new QuestionDefinition(base.type(), p, wordsInsteadOfMeanings, base.explanation(), null, null)));
    }

    private QuestionVersion version(StudyArea area, QuestionDefinition definition) throws Exception {
        return new QuestionVersion("matching", 1, area, EnglishLevel.B2, "k", "K", true, mapper.writeValueAsString(definition));
    }

    private void assertUnavailable(QuestionVersion version) {
        assertThatThrownBy(() -> codec.question(version)).isInstanceOf(LearningProblem.class)
                .extracting("code").isEqualTo("CONTENT_UNAVAILABLE");
    }
}
