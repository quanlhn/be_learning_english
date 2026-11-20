package com.learningenglish.learning;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.learningenglish.account.*;
import com.learningenglish.learning.LearningDtos.*;
import com.learningenglish.review.ReviewInboxService;
import com.learningenglish.review.ReviewItemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doThrow;

@SpringBootTest
@ActiveProfiles("test")
class LearningAtomicityIT {
    @Autowired private LearningService learning;
    @Autowired private LearningLessonRepository lessons;
    @Autowired private QuestionVersionRepository questions;
    @Autowired private AccountService accounts;
    @Autowired private ReviewItemRepository items;
    @Autowired private ObjectMapper mapper;
    @Autowired private JdbcTemplate jdbc;
    @MockitoSpyBean private ReviewInboxService review;
    private UUID owner;
    private LearningLesson lesson;
    private String knowledge;

    @BeforeEach
    void setup() {
        owner = accounts.register(new RegistrationRequest("atomic-" + UUID.randomUUID() + "@example.com", "test-password-123")).id();
        accounts.replaceLearningPreferences(owner, new LearningPreferencesRequest(EnglishLevel.B2, Map.of()));
        knowledge = "knowledge-" + UUID.randomUUID();
        LearningFixtures fixture = new LearningFixtures(questions, lessons, mapper);
        var question = fixture.question(StudyArea.VOCABULARY, EnglishLevel.B2, LearningFixtures.choice(), knowledge);
        lesson = fixture.lesson(StudyArea.VOCABULARY, EnglishLevel.B2, "atomic-" + UUID.randomUUID(), List.of(question));
    }

    @Test
    void simultaneousDuplicateAnswerHasOneResultOneAdvanceAndOneReviewUpdate() throws Exception {
        long attempt = learning.start(owner, lesson.getId(), UUID.randomUUID()).id();
        SubmitRequest request = new SubmitRequest(UUID.randomUUID(), new Answer("b", null, null, null, null, null));
        var workers = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch gate = new CountDownLatch(1);
        try {
            java.util.concurrent.Callable<SubmissionResult> submit = () -> {
                ready.countDown();
                if (!gate.await(5, TimeUnit.SECONDS)) { throw new IllegalStateException("Test start timed out"); }
                return learning.submit(owner, attempt, 1, request);
            };
            var first = workers.submit(submit);
            var second = workers.submit(submit);
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            gate.countDown();
            assertThat(first.get(10, TimeUnit.SECONDS)).isEqualTo(second.get(10, TimeUnit.SECONDS));
        } finally { gate.countDown(); workers.shutdownNow(); workers.awaitTermination(5, TimeUnit.SECONDS); }
        assertThat(countSubmissions(attempt)).isEqualTo(1);
        assertThat(learning.attempt(owner, attempt).progress().answeredQuestions()).isEqualTo(1);
        assertThat(items.findByAccountIdAndKnowledgeKey(owner, knowledge).orElseThrow().getWrongCount()).isEqualTo(1);
    }

    @Test
    void simultaneousStartRetriesCreateOnlyOneAttempt() throws Exception {
        UUID request = UUID.randomUUID();
        var workers = Executors.newFixedThreadPool(2);
        CountDownLatch gate = new CountDownLatch(1);
        try {
            java.util.concurrent.Callable<Long> start = () -> {
                gate.await(5, TimeUnit.SECONDS);
                return learning.start(owner, lesson.getId(), request).id();
            };
            var first = workers.submit(start);
            var second = workers.submit(start);
            gate.countDown();
            assertThat(first.get(10, TimeUnit.SECONDS)).isEqualTo(second.get(10, TimeUnit.SECONDS));
        } finally { gate.countDown(); workers.shutdownNow(); workers.awaitTermination(5, TimeUnit.SECONDS); }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM learning_attempt WHERE account_id=?", Long.class, owner)).isEqualTo(1);
    }

    @Test
    void reviewFailureRollsBackAnswerAndProgressAndRetryRemainsValid() {
        long attempt = learning.start(owner, lesson.getId(), UUID.randomUUID()).id();
        SubmitRequest request = new SubmitRequest(UUID.randomUUID(), new Answer("b", null, null, null, null, null));
        ReviewInboxService target = org.springframework.test.util.AopTestUtils.getUltimateTargetObject(review);
        doThrow(new IllegalStateException("Simulated review write failure")).when(target).recordMistake(eq(owner), any());
        assertThatThrownBy(() -> learning.submit(owner, attempt, 1, request)).isInstanceOf(IllegalStateException.class);
        assertThat(countSubmissions(attempt)).isZero();
        assertThat(learning.attempt(owner, attempt).progress().answeredQuestions()).isZero();
        assertThat(items.findByAccountIdAndKnowledgeKey(owner, knowledge)).isEmpty();
        doCallRealMethod().when(target).recordMistake(eq(owner), any());
        assertThat(learning.submit(owner, attempt, 1, request).reviewQueued()).isTrue();
        assertThat(countSubmissions(attempt)).isEqualTo(1);
    }

    @Test
    void simultaneousMistakesFromDifferentAttemptsShareOneReviewItem() throws Exception {
        long a = learning.start(owner, lesson.getId(), UUID.randomUUID()).id();
        long b = learning.start(owner, lesson.getId(), UUID.randomUUID()).id();
        var workers = Executors.newFixedThreadPool(2);
        CountDownLatch gate = new CountDownLatch(1);
        try {
            var first = workers.submit(() -> { gate.await(5, TimeUnit.SECONDS); return learning.submit(owner, a, 1,
                    new SubmitRequest(UUID.randomUUID(), new Answer("b", null, null, null, null, null))); });
            var second = workers.submit(() -> { gate.await(5, TimeUnit.SECONDS); return learning.submit(owner, b, 1,
                    new SubmitRequest(UUID.randomUUID(), new Answer("b", null, null, null, null, null))); });
            gate.countDown();
            assertThat(first.get(10, TimeUnit.SECONDS).reviewQueued()).isTrue();
            assertThat(second.get(10, TimeUnit.SECONDS).reviewQueued()).isTrue();
        } finally { gate.countDown(); workers.shutdownNow(); workers.awaitTermination(5, TimeUnit.SECONDS); }
        assertThat(items.findByAccountIdAndKnowledgeKey(owner, knowledge).orElseThrow().getWrongCount()).isEqualTo(2);
    }

    private long countSubmissions(long attempt) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM learning_submission WHERE attempt_id=?", Long.class, attempt);
    }
}
