package com.learningenglish.learning;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learningenglish.account.*;
import com.learningenglish.review.ReviewItemRepository;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LearningFlowIT {
    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper mapper;
    @Autowired private AccountService accounts;
    @Autowired private LearningLessonRepository lessons;
    @Autowired private QuestionVersionRepository questions;
    @Autowired private ReviewItemRepository review;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private Flyway flyway;
    @Autowired private javax.sql.DataSource dataSource;
    private LearningFixtures fixtures;
    private UUID owner;
    private String topic;

    @BeforeEach
    void setup() {
        fixtures = new LearningFixtures(questions, lessons, mapper);
        owner = accounts.register(new RegistrationRequest("learning-" + UUID.randomUUID() + "@example.com", "test-password-123")).id();
        accounts.replaceLearningPreferences(owner,
                new LearningPreferencesRequest(EnglishLevel.B2, Map.of(StudyArea.READING, EnglishLevel.C1)));
        topic = "topic-" + UUID.randomUUID();
    }

    @Test
    void catalogUsesEffectiveLevelTopicPaginationAndOwnProgress() throws Exception {
        var reading = lesson(StudyArea.READING, EnglishLevel.C1, LearningFixtures.evidence());
        lesson(StudyArea.READING, EnglishLevel.B2, LearningFixtures.evidence());
        var listening = lesson(StudyArea.LISTENING, EnglishLevel.B2, LearningFixtures.listening());
        mvc.perform(get("/api/learning/lessons").with(learner(owner)).param("area", "READING").param("topic", topic))
                .andExpect(status().isOk()).andExpect(jsonPath("$.selectedLevel").value("C1"))
                .andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.items[0].id").value(reading.getId().toString()))
                .andExpect(jsonPath("$.items[0].status").value("NOT_STARTED"));
        mvc.perform(get("/api/learning/lessons").with(learner(owner)).param("area", "LISTENING").param("topic", topic))
                .andExpect(status().isOk()).andExpect(jsonPath("$.selectedLevel").value("B2"))
                .andExpect(jsonPath("$.items[0].id").value(listening.getId().toString()));
        mvc.perform(get("/api/learning/lessons").with(learner(owner)).param("area", "READING")
                        .param("level", "B2").param("topic", topic).param("page", "1").param("size", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items").isEmpty()).andExpect(jsonPath("$.totalElements").value(1));
        long attempt = start(reading);
        mvc.perform(get("/api/learning/lessons/{id}", reading.getId()).with(learner(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.latestAttemptId").value(attempt))
                .andExpect(jsonPath("$.objective").value("Mục tiêu bài học"));
    }

    @Test
    void overviewAndHistoryCountOnlyOwnAttempts() throws Exception {
        var finished = lesson(StudyArea.GRAMMAR, EnglishLevel.C2, LearningFixtures.choice());
        lesson(StudyArea.GRAMMAR, EnglishLevel.C2, LearningFixtures.choice());
        long done = start(finished);
        submit(done, 1, UUID.randomUUID(), Map.of("optionId", "a"), 200);
        start(finished);
        long open = start(finished);
        String path = "$.levels[?(@.area=='GRAMMAR' && @.level=='C2')]";
        mvc.perform(get("/api/learning/overview").with(learner(owner))).andExpect(status().isOk())
                .andExpect(jsonPath(path + ".completedLessons").value(1))
                .andExpect(jsonPath(path + ".lessons").value(org.hamcrest.Matchers.everyItem(org.hamcrest.Matchers.greaterThanOrEqualTo(2))));
        mvc.perform(get("/api/learning/attempts").with(learner(owner)).param("size", "2")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3)).andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].id").value(open)).andExpect(jsonPath("$.items[0].status").value("IN_PROGRESS"));
        mvc.perform(get("/api/learning/attempts").with(learner(owner)).param("size", "2").param("page", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].id").value(done))
                .andExpect(jsonPath("$.items[0].status").value("COMPLETED")).andExpect(jsonPath("$.items[0].totalQuestions").value(1))
                .andExpect(jsonPath("$.items[0].gradedQuestions").value(1)).andExpect(jsonPath("$.items[0].correctAnswers").value(1));
        UUID stranger = accounts.register(new RegistrationRequest("stranger-" + UUID.randomUUID() + "@example.com", "test-password-123")).id();
        mvc.perform(get("/api/learning/attempts").with(learner(stranger))).andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty());
        mvc.perform(get("/api/learning/overview").with(learner(stranger))).andExpect(status().isOk())
                .andExpect(jsonPath(path + ".completedLessons").value(0));
    }

    @Test
    void emptyFiltersReturnEmptyPageAndInvalidFiltersAre400() throws Exception {
        mvc.perform(get("/api/learning/lessons").with(learner(owner)).param("area", "READING").param("topic", topic))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items").isEmpty());
        for (String[] invalid : List.of(new String[]{"area", "WRITING"}, new String[]{"level", "A1"},
                new String[]{"page", "-1"}, new String[]{"page", "2147483647"},
                new String[]{"size", "51"}, new String[]{"topic", "invalid'"})) {
            var request = get("/api/learning/lessons").with(learner(owner));
            if (!invalid[0].equals("area")) { request.param("area", "READING"); }
            mvc.perform(request.param(invalid[0], invalid[1])).andExpect(status().isBadRequest());
        }
    }

    @Test
    void ac0201WrongListeningRevealsTranscriptAndCreatesOneKnowledgeReviewItem() throws Exception {
        var lesson = lesson(StudyArea.LISTENING, EnglishLevel.B2, LearningFixtures.listening());
        long attempt = start(lesson);
        mvc.perform(get("/api/learning/attempts/{id}", attempt).with(learner(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.currentQuestion.prompt.audioUrl").exists())
                .andExpect(result -> assertThat(result.getResponse().getContentAsString())
                        .doesNotContain("correctOptionIds", "acceptedText", "transcript", "explanation", "rules"));
        UUID request = UUID.randomUUID();
        JsonNode first = submit(attempt, 1, request, Map.of("optionId", "b"), 200);
        assertThat(first.get("correct").asBoolean()).isFalse();
        assertThat(first.at("/feedback/transcript").asText()).contains("8:15 to 8:50");
        assertThat(first.at("/feedback/explanation").asText()).contains("8:50");
        mvc.perform(get("/api/review/items").with(learner(owner))).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.items[0].area").value("LISTENING"))
                .andExpect(jsonPath("$.items[0].wrongCount").value(1));
        long next = start(lesson);
        submit(next, 1, UUID.randomUUID(), Map.of("optionId", "b"), 200);
        JsonNode replay = submit(attempt, 1, request, Map.of("optionId", "b"), 200);
        assertThat(replay).isEqualTo(first);
        mvc.perform(get("/api/review/items").with(learner(owner))).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.items[0].wrongCount").value(2));
    }

    @Test
    void ac0202ContinueStartsAtThirdQuestionAndRetainsFirstTwoExactAnswers() throws Exception {
        var lesson = fixtures.lesson(StudyArea.VOCABULARY, EnglishLevel.B2, topic, List.of(
                question(StudyArea.VOCABULARY, EnglishLevel.B2, LearningFixtures.choice()),
                question(StudyArea.VOCABULARY, EnglishLevel.B2, LearningFixtures.choice()),
                question(StudyArea.VOCABULARY, EnglishLevel.B2, LearningFixtures.choice())));
        long attempt = start(lesson);
        submit(attempt, 1, UUID.randomUUID(), Map.of("optionId", "a"), 200);
        UUID secondId = UUID.randomUUID();
        JsonNode second = submit(attempt, 2, secondId, Map.of("optionId", "b"), 200);
        mvc.perform(get("/api/learning/lessons/{id}/continue", lesson.getId()).with(learner(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.progress.currentPosition").value(3))
                .andExpect(jsonPath("$.answers.length()").value(2)).andExpect(jsonPath("$.answers[1].answer.optionId").value("b"));
        mvc.perform(get("/api/learning/attempts/{id}/result", attempt).with(learner(owner)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ATTEMPT_NOT_FINISHED"));
        submit(attempt, 3, UUID.randomUUID(), Map.of("optionId", "a"), 200);
        assertThat(submit(attempt, 2, secondId, Map.of("optionId", "b"), 200)).isEqualTo(second);
        mvc.perform(get("/api/learning/attempts/{id}/result", attempt).with(learner(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.gradedQuestions").value(3))
                .andExpect(jsonPath("$.correctAnswers").value(2)).andExpect(jsonPath("$.mistakes.length()").value(1));
        mvc.perform(get("/api/learning/lessons/{id}", lesson.getId()).with(learner(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    void ac0203DraftTileEditingAndIncompleteAnswersCreateNoSubmission() throws Exception {
        var lesson = lesson(StudyArea.VOCABULARY, EnglishLevel.B2, LearningFixtures.word());
        long attempt = start(lesson);
        for (int n = 0; n < 2; n++) {
            mvc.perform(get("/api/learning/attempts/{id}/questions/1", attempt).with(learner(owner))).andExpect(status().isOk());
        }
        submit(attempt, 1, UUID.randomUUID(), Map.of("tileIds", List.of("s", "t", "u", "d")), 400);
        assertThat(submissionCount(attempt)).isZero();
        submit(attempt, 1, UUID.randomUUID(), Map.of("tileIds", List.of("s", "t", "u", "d", "y")), 200);
        mvc.perform(get("/api/learning/attempts/{id}/questions/1", attempt).with(learner(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.submission.correct").value(true))
                .andExpect(jsonPath("$.submission.answer.tileIds[0]").value("s"));
    }

    @Test
    void ac0204BothApprovedOrdersPassAndUnapprovedOrderCreatesGrammarReview() throws Exception {
        var lesson = lesson(StudyArea.GRAMMAR, EnglishLevel.B2, LearningFixtures.order());
        for (List<String> order : List.of(List.of("train", "left", "before", "arrived"), List.of("before", "arrived", "train", "left"))) {
            assertThat(submit(start(lesson), 1, UUID.randomUUID(), Map.of("tileIds", order), 200).get("correct").asBoolean()).isTrue();
        }
        assertThat(submit(start(lesson), 1, UUID.randomUUID(),
                Map.of("tileIds", List.of("left", "train", "before", "arrived")), 200).get("correct").asBoolean()).isFalse();
        mvc.perform(get("/api/review/items").with(learner(owner))).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].area").value("GRAMMAR"));
    }

    @Test
    void ac0205TwoScoredQuestionsAndRecordingProduceOneOutOfTwoWithSeparateActivity() throws Exception {
        var lesson = fixtures.lesson(StudyArea.PRONUNCIATION, EnglishLevel.B2, topic, List.of(
                question(StudyArea.PRONUNCIATION, EnglishLevel.B2, LearningFixtures.choice()),
                question(StudyArea.PRONUNCIATION, EnglishLevel.B2, LearningFixtures.choice()),
                question(StudyArea.PRONUNCIATION, EnglishLevel.B2, LearningFixtures.recording())));
        long attempt = start(lesson);
        submit(attempt, 1, UUID.randomUUID(), Map.of("optionId", "a"), 200);
        submit(attempt, 2, UUID.randomUUID(), Map.of("optionId", "b"), 200);
        JsonNode recording = submit(attempt, 3, UUID.randomUUID(), Map.of("activityStatus", "COMPLETED"), 200);
        assertThat(recording.get("graded").asBoolean()).isFalse();
        assertThat(recording.get("correct").isNull()).isTrue();
        mvc.perform(get("/api/learning/attempts/{id}/result", attempt).with(learner(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalQuestions").value(3))
                .andExpect(jsonPath("$.gradedQuestions").value(2)).andExpect(jsonPath("$.correctAnswers").value(1))
                .andExpect(jsonPath("$.activities[0].answer.activityStatus").value("COMPLETED"));
    }

    @Test
    void ac0206WrongReadingEvidenceIsIdentifiedAndMissingEvidenceIsNotScored() throws Exception {
        long attempt = start(lesson(StudyArea.READING, EnglishLevel.C1, LearningFixtures.evidence()));
        submit(attempt, 1, UUID.randomUUID(), Map.of("optionId", "a"), 400);
        assertThat(submissionCount(attempt)).isZero();
        JsonNode result = submit(attempt, 1, UUID.randomUUID(), Map.of("optionId", "a", "evidenceId", "s2"), 200);
        assertThat(result.get("correct").asBoolean()).isFalse();
        assertThat(result.get("answerCorrect").asBoolean()).isTrue();
        assertThat(result.get("evidenceCorrect").asBoolean()).isFalse();
        assertThat(result.at("/feedback/correctEvidenceIds/0").asText()).isEqualTo("s1");
    }

    @Test
    void permissionDeniedMicrophoneCanSkipWithoutScoreOrReviewItem() throws Exception {
        long attempt = start(lesson(StudyArea.PRONUNCIATION, EnglishLevel.B2, LearningFixtures.recording()));
        submit(attempt, 1, UUID.randomUUID(), Map.of("activityStatus", "SKIPPED"), 200);
        mvc.perform(get("/api/learning/attempts/{id}/result", attempt).with(learner(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.gradedQuestions").value(0))
                .andExpect(jsonPath("$.activities[0].answer.activityStatus").value("SKIPPED"));
        mvc.perform(get("/api/review/items").with(learner(owner))).andExpect(status().isOk()).andExpect(jsonPath("$.items").isEmpty());
    }

    @Test
    void cannotSkipAheadReuseRequestForDifferentPayloadOrResubmitWithNewId() throws Exception {
        var lesson = fixtures.lesson(StudyArea.VOCABULARY, EnglishLevel.B2, topic, List.of(
                question(StudyArea.VOCABULARY, EnglishLevel.B2, LearningFixtures.choice()),
                question(StudyArea.VOCABULARY, EnglishLevel.B2, LearningFixtures.choice())));
        long attempt = start(lesson);
        mvc.perform(get("/api/learning/attempts/{id}/questions/2", attempt).with(learner(owner)))
                .andExpect(status().isConflict());
        submit(attempt, 2, UUID.randomUUID(), Map.of("optionId", "a"), 409);
        UUID request = UUID.randomUUID();
        submit(attempt, 1, request, Map.of("optionId", "b"), 200);
        submit(attempt, 1, request, Map.of("optionId", "a"), 409);
        submit(attempt, 1, UUID.randomUUID(), Map.of("optionId", "b"), 409);
        assertThat(submissionCount(attempt)).isEqualTo(1);
    }

    @Test
    void ownershipSessionCsrfAndLevelSetupAreEnforced() throws Exception {
        var lesson = lesson(StudyArea.VOCABULARY, EnglishLevel.B2, LearningFixtures.choice());
        long attempt = start(lesson);
        UUID other = accounts.register(new RegistrationRequest("other-" + UUID.randomUUID() + "@example.com", "test-password-123")).id();
        mvc.perform(get("/api/learning/lessons").param("area", "VOCABULARY")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/learning/attempts/{id}", attempt).with(learner(other))).andExpect(status().isNotFound());
        mvc.perform(get("/api/learning/attempts/{id}/questions/1", attempt).with(learner(other))).andExpect(status().isNotFound());
        mvc.perform(get("/api/learning/attempts/{id}/result", attempt).with(learner(other))).andExpect(status().isNotFound());
        accounts.replaceLearningPreferences(other, new LearningPreferencesRequest(EnglishLevel.B2, Map.of()));
        mvc.perform(post("/api/learning/attempts/{id}/questions/1/submissions", attempt).with(learner(other)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(
                                Map.of("requestId", UUID.randomUUID(), "answer", Map.of("optionId", "b")))))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/review/items").with(learner(other))).andExpect(status().isOk()).andExpect(jsonPath("$.items").isEmpty());
        mvc.perform(post("/api/learning/lessons/{id}/attempts", lesson.getId())
                        .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of("requestId", UUID.randomUUID()))))
                .andExpect(status().isUnauthorized());
        UUID incomplete = accounts.register(new RegistrationRequest("setup-" + UUID.randomUUID() + "@example.com", "test-password-123")).id();
        mvc.perform(get("/api/learning/lessons").with(learner(incomplete)).param("area", "VOCABULARY"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("LEVEL_REQUIRED"));
        assertThat(submissionCount(attempt)).isZero();
    }

    @Test
    void startRetryIsIdempotentAndCannotReuseTheKeyForAnotherLesson() throws Exception {
        var lesson = lesson(StudyArea.VOCABULARY, EnglishLevel.B2, LearningFixtures.choice());
        var other = lesson(StudyArea.VOCABULARY, EnglishLevel.B2, LearningFixtures.text());
        UUID key = UUID.randomUUID();
        long first = start(lesson, key);
        assertThat(start(lesson, key)).isEqualTo(first);
        mvc.perform(post("/api/learning/lessons/{id}/attempts", other.getId()).with(learner(owner)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of("requestId", key))))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("REQUEST_ID_REUSED"));
    }

    @Test
    void publishedRevisionDoesNotChangePreviouslyAssignedQuestionOrGrade() throws Exception {
        String key = "revision-" + UUID.randomUUID();
        var original = fixtures.version(key, 1, StudyArea.LISTENING, EnglishLevel.B2, LearningFixtures.listening(), "k-" + topic, true);
        var lesson = fixtures.lesson(StudyArea.LISTENING, EnglishLevel.B2, topic, List.of(original));
        long oldAttempt = start(lesson);
        var base = LearningFixtures.listening();
        var changed = new QuestionDefinition(base.type(), base.prompt(), new QuestionDefinition.Rules(null,
                List.of("b"), null, null, null, false, false), "New explanation", null, "New transcript");
        var revised = fixtures.version(key, 2, StudyArea.LISTENING, EnglishLevel.B2, changed, "k-" + topic, true);
        jdbc.update("UPDATE learning_lesson_question SET question_version_id=? WHERE lesson_id=? AND position=0", revised.getId(), lesson.getId());
        JsonNode old = submit(oldAttempt, 1, UUID.randomUUID(), Map.of("optionId", "a"), 200);
        assertThat(old.get("correct").asBoolean()).isTrue();
        assertThat(old.get("questionVersionId").asText()).isEqualTo(original.getId().toString());
        assertThat(old.at("/feedback/transcript").asText()).contains("8:15 to 8:50");
        assertThat(submit(start(lesson), 1, UUID.randomUUID(), Map.of("optionId", "a"), 200).get("correct").asBoolean()).isFalse();
    }

    @Test
    void draftAndUnreviewedContentAreNotAssignedAndApiDocumentationIsAvailable() throws Exception {
        var version = fixtures.version("draft-" + topic, 1, StudyArea.VOCABULARY, EnglishLevel.B2,
                LearningFixtures.choice(), "k-" + topic, false);
        var lesson = fixtures.lesson(StudyArea.VOCABULARY, EnglishLevel.B2, topic, List.of(version));
        mvc.perform(post("/api/learning/lessons/{id}/attempts", lesson.getId()).with(learner(owner)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of("requestId", UUID.randomUUID()))))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CONTENT_UNAVAILABLE"));
        jdbc.update("UPDATE learning_lesson SET published=FALSE WHERE id=?", lesson.getId());
        mvc.perform(get("/api/learning/lessons/{id}", lesson.getId()).with(learner(owner))).andExpect(status().isNotFound());
        assertThat(flyway.validateWithResult().validationSuccessful).isTrue();
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/learning/lessons'].get").exists())
                .andExpect(jsonPath("$.paths['/api/review/items'].get").exists());
    }

    @Test
    void localExampleSqlCanBeImportedAndBothLessonsAreUsable() throws Exception {
        String sql = java.nio.file.Files.readString(java.nio.file.Path.of("examples/learning-content.sql"));
        UUID vocab = UUID.randomUUID();
        UUID reading = UUID.randomUUID();
        sql = sql.replace("10000000-0000-0000-0000-000000000001", UUID.randomUUID().toString())
                .replace("10000000-0000-0000-0000-000000000002", UUID.randomUUID().toString())
                .replace("20000000-0000-0000-0000-000000000001", vocab.toString())
                .replace("20000000-0000-0000-0000-000000000002", reading.toString())
                .replace("example-make-a-decision", "example-make-" + UUID.randomUUID())
                .replace("example-reading-evidence", "example-reading-" + UUID.randomUUID())
                .replace("BEGIN;", "").replace("COMMIT;", "");
        // Isolate fixed example IDs/keys so the opt-in PostgreSQL suite can run more than once.
        new org.springframework.jdbc.datasource.init.ResourceDatabasePopulator(
                new org.springframework.core.io.ByteArrayResource(sql.getBytes(java.nio.charset.StandardCharsets.UTF_8)))
                .execute(dataSource);
        long v = start(lessons.findById(vocab).orElseThrow());
        assertThat(submit(v, 1, UUID.randomUUID(), Map.of("text", "make"), 200).get("correct").asBoolean()).isTrue();
        long r = start(lessons.findById(reading).orElseThrow());
        assertThat(submit(r, 1, UUID.randomUUID(), Map.of("optionId", "a", "evidenceId", "s1"), 200)
                .get("correct").asBoolean()).isTrue();
    }

    @Test
    void todayContinueFindsLatestUnfinishedAttemptWithoutCreatingOrScoringAnything() throws Exception {
        mvc.perform(get("/api/learning/continue").with(learner(owner))).andExpect(status().isNotFound());
        var vocab = lesson(StudyArea.VOCABULARY, EnglishLevel.B2, LearningFixtures.text());
        long unfinished = start(vocab);
        var listening = lesson(StudyArea.LISTENING, EnglishLevel.B2, LearningFixtures.listening());
        long newest = start(listening);
        mvc.perform(get("/api/learning/continue").with(learner(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(newest));
        mvc.perform(get("/media/test/departure.wav").with(learner(owner))).andExpect(status().isNotFound());
        assertThat(submissionCount(newest)).isZero();
        mvc.perform(get("/api/learning/attempts/{id}", newest).with(learner(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.progress.answeredQuestions").value(0));
        submit(newest, 1, UUID.randomUUID(), Map.of("optionId", "a"), 200);
        mvc.perform(get("/api/learning/continue").with(learner(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(unfinished));
        assertThat(submissionCount(unfinished)).isZero();
    }

    private LearningLesson lesson(StudyArea area, EnglishLevel level, QuestionDefinition definition) {
        return fixtures.lesson(area, level, topic, List.of(question(area, level, definition)));
    }
    private QuestionVersion question(StudyArea area, EnglishLevel level, QuestionDefinition definition) {
        return fixtures.question(area, level, definition, "knowledge-" + UUID.randomUUID());
    }
    private long start(LearningLesson lesson) throws Exception { return start(lesson, UUID.randomUUID()); }
    private long start(LearningLesson lesson, UUID key) throws Exception {
        MvcResult result = mvc.perform(post("/api/learning/lessons/{id}/attempts", lesson.getId()).with(learner(owner)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of("requestId", key))))
                .andExpect(status().isOk()).andReturn();
        return mapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }
    private JsonNode submit(long attempt, int position, UUID key, Map<String, ?> answer, int expected) throws Exception {
        MvcResult result = mvc.perform(post("/api/learning/attempts/{id}/questions/{position}/submissions", attempt, position)
                        .with(learner(owner)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("requestId", key, "answer", answer))))
                .andExpect(status().is(expected)).andReturn();
        return mapper.readTree(result.getResponse().getContentAsString());
    }
    private RequestPostProcessor learner(UUID id) { return user(id.toString()).roles("LEARNER"); }
    private long submissionCount(long attempt) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM learning_submission WHERE attempt_id=?", Long.class, attempt);
    }
}
