package com.learningenglish.testing;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learningenglish.account.*;
import com.learningenglish.learning.*;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

@SpringBootTest(properties = "app.matches.scheduling-enabled=false")
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class ReviewMatchSupport {
    @Autowired protected MockMvc mvc;
    @Autowired protected ObjectMapper mapper;
    @Autowired protected AccountService accounts;
    @Autowired protected LearningLessonRepository lessons;
    @Autowired protected QuestionVersionRepository questions;
    @MockitoBean protected Clock clock;
    protected AtomicReference<Instant> now;
    protected LearningFixtures fixtures;
    protected UUID owner;
    @BeforeEach void baseSetup() {
        now = new AtomicReference<>(Instant.parse("2030-01-01T00:00:00Z"));
        when(clock.instant()).thenAnswer(invocation -> now.get());
        when(clock.getZone()).thenReturn(ZoneOffset.UTC);
        fixtures = new LearningFixtures(questions, lessons, mapper);
        owner = account();
    }
    protected UUID account() {
        UUID id = accounts.register(new RegistrationRequest("flow-" + UUID.randomUUID() + "@example.com", "test-password-123")).id();
        accounts.replaceLearningPreferences(id, new LearningPreferencesRequest(EnglishLevel.B2, Map.of()));
        return id;
    }
    protected RequestPostProcessor learner(UUID id) { return user(id.toString()).roles("LEARNER"); }
    protected <T> java.util.List<T> parallel(java.util.concurrent.Callable<T> a, java.util.concurrent.Callable<T> b) throws Exception {
        var pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        var gate = new java.util.concurrent.CountDownLatch(1);
        try {
            var first = pool.submit(() -> { gate.await(5, java.util.concurrent.TimeUnit.SECONDS); return a.call(); });
            var second = pool.submit(() -> { gate.await(5, java.util.concurrent.TimeUnit.SECONDS); return b.call(); });
            gate.countDown();
            return java.util.List.of(first.get(10, java.util.concurrent.TimeUnit.SECONDS), second.get(10, java.util.concurrent.TimeUnit.SECONDS));
        } finally { gate.countDown(); pool.shutdownNow(); pool.awaitTermination(5, java.util.concurrent.TimeUnit.SECONDS); }
    }
}
