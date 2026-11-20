package com.learningenglish.learning;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.learningenglish.account.EnglishLevel;
import com.learningenglish.account.StudyArea;
import org.junit.jupiter.api.Test;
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

    private void assertUnavailable(QuestionVersion version) {
        assertThatThrownBy(() -> codec.question(version)).isInstanceOf(LearningProblem.class)
                .extracting("code").isEqualTo("CONTENT_UNAVAILABLE");
    }
}
