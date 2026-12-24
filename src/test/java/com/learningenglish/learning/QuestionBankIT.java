package com.learningenglish.learning;

import java.util.UUID;
import com.learningenglish.account.*;
import com.learningenglish.testing.ReviewMatchSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import static org.assertj.core.api.Assertions.*;

class QuestionBankIT extends ReviewMatchSupport {
    @Autowired private QuestionBank bank;
    @Autowired private LearningService learning;
    @Test void newTelegramSelectionExcludesWebStudiedAndReservedKnowledgeAndCollapsesVersions() {
        String studied="studied-"+UUID.randomUUID(),reserved="reserved-"+UUID.randomUUID(),fresh="fresh-"+UUID.randomUUID();
        var old=fixtures.question(StudyArea.VOCABULARY,EnglishLevel.C1,LearningFixtures.choice(),studied);
        var lesson=fixtures.lesson(StudyArea.VOCABULARY,EnglishLevel.C1,"selector-"+UUID.randomUUID(),java.util.List.of(old));
        var attempt=learning.start(owner,lesson.getId(),UUID.randomUUID());
        learning.submit(owner,attempt.id(),1,new LearningDtos.SubmitRequest(UUID.randomUUID(),new LearningDtos.Answer("a",null,null,null,null,null)));
        fixtures.question(StudyArea.VOCABULARY,EnglishLevel.C1,LearningFixtures.choice(),reserved);
        fixtures.question(StudyArea.VOCABULARY,EnglishLevel.C1,LearningFixtures.choice(),fresh);
        fixtures.question(StudyArea.VOCABULARY,EnglishLevel.C1,LearningFixtures.text(),fresh);
        var selected=bank.newQuestions(owner,StudyArea.VOCABULARY,EnglishLevel.C1,100,java.util.Set.of(reserved));
        assertThat(selected).extracting(QuestionBank.ReviewedQuestion::knowledgeKey).contains(fresh).doesNotContain(studied,reserved);
        assertThat(selected.stream().filter(q->q.knowledgeKey().equals(fresh))).hasSize(1);
    }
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
    @Test void drawsDifferentQuestionsFromASmallPool() {
        for (int index = 0; index < 12; index++) { fixtures.question(StudyArea.READING, EnglishLevel.C2, LearningFixtures.choice(), "small-" + UUID.randomUUID()); }
        var seen = new java.util.HashSet<UUID>();
        for (int round = 0; round < 12; round++) { bank.matchQuestions(StudyArea.READING, EnglishLevel.C2, 3).forEach(question -> seen.add(question.id())); }
        assertThat(seen.size()).isGreaterThan(6);
    }
    @Test void selfRecordingCannotEnterScoredMatchPool() {
        fixtures.question(StudyArea.PRONUNCIATION, EnglishLevel.C2, LearningFixtures.recording(), "self-" + UUID.randomUUID());
        assertThatThrownBy(() -> bank.matchQuestions(StudyArea.PRONUNCIATION, EnglishLevel.C2, 1))
                .isInstanceOf(LearningProblem.class).extracting("code").isEqualTo("INSUFFICIENT_CONTENT");
    }
}
