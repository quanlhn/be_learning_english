package com.learningenglish.vocabulary;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learningenglish.account.EnglishLevel;
import com.learningenglish.learning.QuestionCodec;
import com.learningenglish.learning.QuestionGrader;
import com.learningenglish.learning.LearningContentAuthoringService;
import com.learningenglish.vocabulary.VocabularyLessonGenerator.Specification;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.any;

class VocabularyLessonGenerationIT {
    private final ObjectMapper mapper = new ObjectMapper();
    private JdbcTemplate jdbc;
    private DataSourceTransactionManager transactions;
    private VocabularyLessonGenerationService service;
    private Specification specification;

    @BeforeEach void setup() {
        var ds = new DriverManagerDataSource("jdbc:h2:mem:generation-" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1", "sa", "");
        Flyway.configure().dataSource(ds).locations("classpath:db/migration").load().migrate();
        jdbc = new JdbcTemplate(ds); transactions = new DataSourceTransactionManager(ds);
        service = service(new QuestionCodec(mapper));
        specification = new Specification(EnglishLevel.B1, VocabularyGenerationFixtures.seed(jdbc), 8, 3);
    }

    @Test void previewIsReadOnlyAndGenerationIsIdempotentDraftWithSourceLinks() {
        var preview = service.preview(specification);
        assertThat(preview.plan().questionCount()).isEqualTo(8);
        assertThat(count("learning_question_version")).isZero();
        assertThat(count("vocabulary_generation_run")).isZero();
        UUID request = UUID.randomUUID();
        var run = service.generate(request, specification);
        assertThat(run.contentHash()).isEqualTo(preview.contentHash());
        assertThat(run.lessons()).hasSize(3);
        assertThat(run.status()).isEqualTo("DRAFT");
        assertThat(service.generate(request, specification)).isEqualTo(run);
        assertThat(service.show(request)).isEqualTo(run);
        assertThat(count("vocabulary_question_origin")).isEqualTo(8);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM learning_question_version WHERE approved=TRUE", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM learning_lesson WHERE published=TRUE", Integer.class)).isZero();
        assertThatThrownBy(() -> service.generate(request, new Specification(EnglishLevel.B1, specification.topicId(), 7, 3)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("different parameters");
        assertThat(count("learning_question_version")).isEqualTo(8);
    }

    @Test void reviewedPublicationCreatesNewVersionsWithoutMutatingDraftsAndReplaysSafely() {
        UUID request = UUID.randomUUID(); var draft = service.generate(request, specification);
        var definitions = jdbc.queryForList("SELECT definition_json FROM learning_question_version ORDER BY id", String.class);
        assertThatThrownBy(() -> service.publish(request, "0".repeat(64))).isInstanceOf(IllegalArgumentException.class);
        var published = service.publish(request, draft.contentHash());
        assertThat(published.status()).isEqualTo("PUBLISHED");
        assertThat(count("learning_question_version")).isEqualTo(16);
        assertThat(jdbc.queryForList("SELECT definition_json FROM learning_question_version WHERE approved=FALSE ORDER BY id", String.class)).isEqualTo(definitions);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM learning_lesson_question lq JOIN learning_question_version q ON q.id=lq.question_version_id WHERE q.approved=FALSE", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM learning_lesson WHERE published=TRUE", Integer.class)).isEqualTo(3);
        assertThat(service.publish(request, draft.contentHash())).isEqualTo(published);
        assertThat(count("learning_question_version")).isEqualTo(16);
        assertThat(jdbc.queryForObject("SELECT reviewed_hash FROM vocabulary_generation_run WHERE id=?", String.class, request)).isEqualTo(draft.contentHash());
    }

    @Test void rejectsTamperedQuestionOrPlanBeforeAnyPublication() {
        UUID request = UUID.randomUUID(); var run = service.generate(request, specification);
        jdbc.update("UPDATE learning_question_version SET definition_json='{}' WHERE id=?", run.lessons().get(0).questions().get(0).draftVersionId());
        assertThatThrownBy(() -> service.publish(request, run.contentHash())).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("changed");
        assertThat(count("learning_question_version")).isEqualTo(8);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM learning_lesson WHERE published=TRUE", Integer.class)).isZero();
        jdbc.update("UPDATE vocabulary_generation_run SET plan_json='{}' WHERE id=?", request);
        assertThatThrownBy(() -> service.show(request)).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("modified");
    }

    @Test void rollbackCoversEarlierLessonsAndVersionsOnLateGenerationOrPublicationFailure() throws Exception {
        var failing = service(failingCodec());
        assertThatThrownBy(() -> failing.generate(UUID.randomUUID(), specification)).isInstanceOf(IllegalArgumentException.class);
        assertThat(count("learning_question_version")).isZero();
        assertThat(count("learning_lesson")).isZero();
        assertThat(count("vocabulary_generation_run")).isZero();
        UUID request = UUID.randomUUID(); var run = service.generate(request, specification);
        var failPublish = service(failingCodec());
        assertThatThrownBy(() -> failPublish.publish(request, run.contentHash())).isInstanceOf(IllegalArgumentException.class);
        assertThat(count("learning_question_version")).isEqualTo(8);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM learning_lesson WHERE published=TRUE", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM vocabulary_question_origin WHERE published_question_version_id IS NOT NULL", Integer.class)).isZero();
        assertThat(service.show(request).status()).isEqualTo("DRAFT");
    }

    @Test void concurrentSameRequestProducesOnlyOneDraftRun() throws Exception {
        var pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        var start = new java.util.concurrent.CountDownLatch(1);
        UUID request = UUID.randomUUID();
        try {
            var first = pool.submit(() -> { start.await(); return service.generate(request, specification); });
            var second = pool.submit(() -> { start.await(); return service.generate(request, specification); });
            start.countDown();
            assertThat(first.get(10, TimeUnit.SECONDS)).isEqualTo(second.get(10, TimeUnit.SECONDS));
            assertThat(count("vocabulary_generation_run")).isEqualTo(1);
            assertThat(count("learning_question_version")).isEqualTo(8);
        } finally { pool.shutdownNow(); }
    }

    @Test void suppliedCsvVocabularyProducesCodecValidatedDraftsAndRetainsSourceWarnings() throws Exception {
        new VocabularyImportService(jdbc, transactions, mapper).importFiles(new VocabularyImportFiles(mapper).readDirectory(Path.of("data")));
        for (EnglishLevel level : List.of(EnglishLevel.B1, EnglishLevel.B2, EnglishLevel.C1)) {
            var run = service.generate(UUID.randomUUID(), new Specification(level, null, 20, 10));
            assertThat(run.plan().questionCount()).isEqualTo(20);
            assertThat(run.plan().lessons()).allMatch(lesson -> lesson.questions().size() <= 10);
            assertThat(run.plan().lessons().stream().flatMap(l -> l.questions().stream()))
                    .allMatch(q -> q.reviewFlags().contains("UNREVIEWED_SOURCE") && q.reviewFlags().contains("SOURCE_LICENSE_REVIEW_REQUIRED"));
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM learning_question_version WHERE approved=TRUE", Integer.class)).isZero();
    }

    @Test void concurrentPublicationOfTheSameReviewedRunCreatesOneSetOfApprovedVersions() throws Exception {
        UUID request = UUID.randomUUID(); var run = service.generate(request, specification);
        var pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        var start = new java.util.concurrent.CountDownLatch(1);
        try {
            var first = pool.submit(() -> { start.await(); return service.publish(request, run.contentHash()); });
            var second = pool.submit(() -> { start.await(); return service.publish(request, run.contentHash()); });
            start.countDown();
            assertThat(first.get(10, TimeUnit.SECONDS)).isEqualTo(second.get(10, TimeUnit.SECONDS));
            assertThat(count("learning_question_version")).isEqualTo(16);
        } finally { pool.shutdownNow(); }
    }

    @Test void upgradesV9WithoutChangingExistingVocabularyOrQuestionRows() {
        var ds = new DriverManagerDataSource("jdbc:h2:mem:generation-upgrade-" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1", "sa", "");
        Flyway.configure().dataSource(ds).locations("classpath:db/migration").target("9").load().migrate();
        var old = new JdbcTemplate(ds); VocabularyGenerationFixtures.seed(old);
        var upgraded = Flyway.configure().dataSource(ds).locations("classpath:db/migration").load(); upgraded.migrate();
        assertThat(upgraded.info().current().getVersion().toString()).isEqualTo("10");
        assertThat(old.queryForObject("SELECT COUNT(*) FROM vocabulary_sense", Integer.class)).isEqualTo(8);
        assertThat(old.queryForObject("SELECT COUNT(*) FROM vocabulary_generation_run", Integer.class)).isZero();
    }

    private QuestionCodec failingCodec() throws Exception {
        var codec = spy(new QuestionCodec(mapper)); var calls = new AtomicInteger();
        doAnswer(invocation -> { if (calls.incrementAndGet() == 3) { throw new IllegalArgumentException("Injected failure"); } return invocation.callRealMethod(); })
                .when(codec).question(any());
        return codec;
    }
    private VocabularyLessonGenerationService service(QuestionCodec codec) {
        return new VocabularyLessonGenerationService(jdbc, transactions, mapper, new VocabularyLessonGenerator(),
                new LearningContentAuthoringService(jdbc, mapper, codec, new QuestionGrader()));
    }
    private long count(String table) { return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Long.class); }
}
