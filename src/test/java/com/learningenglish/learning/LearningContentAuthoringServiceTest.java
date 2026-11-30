package com.learningenglish.learning;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learningenglish.account.EnglishLevel;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class LearningContentAuthoringServiceTest {
    @Test void requiresCallerWriteTransactionBeforeAnyDatabaseOperation() {
        var jdbc = mock(JdbcTemplate.class); var mapper = new ObjectMapper();
        var authoring = new LearningContentAuthoringService(jdbc, mapper, new QuestionCodec(mapper), new QuestionGrader());
        var lesson = new LearningContentAuthoringService.Lesson(UUID.randomUUID(), "Draft", "Objective", "topic", "Topic", EnglishLevel.B1, List.of());
        assertThatThrownBy(() -> authoring.createDraft(lesson)).isInstanceOf(IllegalStateException.class).hasMessageContaining("write transaction");
        assertThatThrownBy(() -> authoring.publish(lesson, Map.of())).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(jdbc);
    }
}
