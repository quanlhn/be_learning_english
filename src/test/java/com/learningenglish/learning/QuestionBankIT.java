package com.learningenglish.learning;

import java.util.UUID;
import com.learningenglish.account.*;
import com.learningenglish.testing.ReviewMatchSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import static org.assertj.core.api.Assertions.*;

class QuestionBankIT extends ReviewMatchSupport {
    @Autowired private QuestionBank bank;
    @Test void choosesOnlyApprovedValidScoredContentAndRejectsInsufficientPool() {
        var usable = fixtures.question(StudyArea.LISTENING, EnglishLevel.C2, LearningFixtures.listening(), "pool-" + UUID.randomUUID());
        fixtures.version("draft-" + UUID.randomUUID(), 1, StudyArea.LISTENING, EnglishLevel.C2,
                LearningFixtures.listening(), "draft", false);
        questions.saveAndFlush(new QuestionVersion("broken-" + UUID.randomUUID(), 1, StudyArea.LISTENING, EnglishLevel.C2,
                "broken", "Broken", true, "{}"));
        assertThat(bank.matchQuestions(StudyArea.LISTENING, EnglishLevel.C2, 1).get(0).id()).isEqualTo(usable.getId());
        assertThatThrownBy(() -> bank.matchQuestions(StudyArea.LISTENING, EnglishLevel.C2, 2))
                .isInstanceOf(LearningProblem.class).extracting("code").isEqualTo("INSUFFICIENT_CONTENT");
    }
    @Test void selfRecordingCannotEnterScoredMatchPool() {
        fixtures.question(StudyArea.PRONUNCIATION, EnglishLevel.C2, LearningFixtures.recording(), "self-" + UUID.randomUUID());
        assertThatThrownBy(() -> bank.matchQuestions(StudyArea.PRONUNCIATION, EnglishLevel.C2, 1))
                .isInstanceOf(LearningProblem.class).extracting("code").isEqualTo("INSUFFICIENT_CONTENT");
    }
}
