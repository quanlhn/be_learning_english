package com.learningenglish.vocabulary;

import java.util.Map;
import java.util.UUID;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learningenglish.account.*;
import com.learningenglish.vocabulary.VocabularyLessonGenerator.Specification;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"app.matches.scheduling-enabled=false", "app.telegram.worker-enabled=false"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class VocabularyGeneratedLearningIT {
    @Autowired JdbcTemplate jdbc;
    @Autowired VocabularyLessonGenerationService generation;
    @Autowired AccountService accounts;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;

    @Test void generatedLessonsUseExistingLearningApiAndNewPublicationKeepsAssignedAnswersPinned() throws Exception {
        UUID topic = VocabularyGenerationFixtures.seed(jdbc);
        UUID owner = accounts.register(new RegistrationRequest("generated-" + UUID.randomUUID() + "@example.com", "test-password-123")).id();
        accounts.replaceLearningPreferences(owner, new LearningPreferencesRequest(EnglishLevel.B1, Map.of()));
        var principal = user(owner.toString()).roles("LEARNER");
        var specification = new Specification(EnglishLevel.B1, topic, 8, 3);
        UUID request = UUID.randomUUID(); var draft = generation.generate(request, specification);
        mvc.perform(get("/api/learning/lessons").with(principal).param("area", "VOCABULARY").param("level", "B1").param("topic", "vocab-" + topic))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        var published = generation.publish(request, draft.contentHash());
        mvc.perform(get("/api/learning/lessons").with(principal).param("area", "VOCABULARY").param("level", "B1").param("topic", "vocab-" + topic))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(3));
        var lesson = published.lessons().get(0);
        var start = mvc.perform(post("/api/learning/lessons/{id}/attempts", lesson.lessonId()).with(principal)
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of("requestId", UUID.randomUUID()))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.currentQuestion.rules").doesNotExist()).andReturn();
        long attempt = mapper.readTree(start.getResponse().getContentAsString()).path("id").asLong();
        String answer = draft.plan().lessons().get(0).questions().get(0).definition().rules().correctOptionIds().get(0);
        mvc.perform(post("/api/learning/attempts/{id}/questions/1/submissions", attempt).with(principal)
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of("requestId", UUID.randomUUID(), "answer", Map.of("optionId", answer)))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.correct").value(true));
        UUID nextRequest = UUID.randomUUID(); var next = generation.generate(nextRequest, specification);
        generation.publish(nextRequest, next.contentHash());
        mvc.perform(get("/api/learning/attempts/{id}/questions/1", attempt).with(principal))
                .andExpect(status().isOk()).andExpect(jsonPath("$.questionVersionId").value(lesson.questions().get(0).publishedVersionId().toString()))
                .andExpect(jsonPath("$.submission.correct").value(true));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM vocabulary_question_origin WHERE generation_id=? AND published_question_version_id IS NOT NULL", Integer.class, request)).isEqualTo(8);
    }
}
