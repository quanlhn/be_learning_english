package com.learningenglish.vocabulary;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import static org.assertj.core.api.Assertions.*;

class VocabularyImportIT {
    private final ObjectMapper mapper = new ObjectMapper();
    private JdbcTemplate jdbc;
    private VocabularyImportService service;

    @BeforeEach void setup() {
        var ds = new DriverManagerDataSource("jdbc:h2:mem:vocabulary-" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1", "sa", "");
        Flyway.configure().dataSource(ds).locations("classpath:db/migration").load().migrate();
        jdbc = new JdbcTemplate(ds);
        service = new VocabularyImportService(jdbc, new DataSourceTransactionManager(ds), mapper);
    }

    @Test void importsEverySuppliedRecordPreservesFirstRowsAndRepairsWithoutPublishingQuestions() throws Exception {
        var files = new VocabularyImportFiles(mapper).readDirectory(Path.of("data"));
        assertThat(files).extracting(VocabularyImportFiles.File::nonblankCount).containsExactly(1322, 781, 987);
        var result = service.importFiles(files);
        assertThat(result.batches()).hasSize(3).allMatch(batch -> !batch.replayed());
        assertThat(count("vocabulary_import_batch")).isEqualTo(3);
        assertThat(count("vocabulary_import_record")).isEqualTo(3092);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM vocabulary_import_record WHERE status='BLANK'", Integer.class)).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM vocabulary_sense WHERE review_status <> 'DRAFT'", Integer.class)).isZero();
        assertThat(count("learning_question_version")).isZero();
        assertThat(jdbc.queryForList("SELECT headword FROM vocabulary_entry WHERE headword IN ('backpack','hate','apartment buildings')", String.class))
                .containsExactlyInAnyOrder("backpack", "hate", "apartment buildings");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM vocabulary_entry WHERE headword LIKE 'health facilities (hospital,%'", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM vocabulary_topic WHERE title='sức khỏe, thuốc và bài tập'", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM vocabulary_import_record WHERE normalization_notes_json LIKE '%JOINED_HEADWORD_COMMAS%'", Integer.class)).isEqualTo(14);
        long entries = count("vocabulary_entry"), senses = count("vocabulary_sense"), contexts = count("vocabulary_sense_context");
        System.out.printf("Supplied CSV totals: entries=%d senses=%d contexts=%d topics=%d pronunciations=%d sourceRecords=%d%n",
                entries, senses, contexts, count("vocabulary_topic"), count("vocabulary_pronunciation"), count("vocabulary_import_record"));
        assertThat(contexts).isLessThan(3090);
        var replay = service.importFiles(files);
        assertThat(replay.batches()).allMatch(VocabularyImportService.BatchResult::replayed);
        assertThat(count("vocabulary_entry")).isEqualTo(entries);
        assertThat(count("vocabulary_sense")).isEqualTo(senses);
        assertThat(count("vocabulary_sense_context")).isEqualTo(contexts);
        assertThat(count("vocabulary_import_record")).isEqualTo(3092);
        for (var file : files) {
            String stored = jdbc.queryForObject("SELECT r.raw_fields_json FROM vocabulary_import_record r JOIN vocabulary_import_batch b ON b.id=r.batch_id WHERE b.file_name=? AND r.record_number=1", String.class, file.name());
            assertThat(mapper.readTree(stored)).isEqualTo(mapper.readTree(file.records().get(0).rawJson()));
        }
    }

    @Test void retainsDifferentMeaningsLevelsTopicsAndPronunciationsWhileDeduplicatingIdenticalOccurrences() {
        var a = row("bank", "/bæŋk/", "ngân hàng", "Money", "noun");
        var b = row("bank", "", "bờ sông", "Nature", "noun");
        var c = row("bank", "/other/", "ngân hàng", "Business", "noun");
        var first = file("first.csv", "B1", "1", a, a, b);
        var second = file("second.csv", "B2", "2", c);
        service.importFiles(List.of(first, second));
        assertThat(count("vocabulary_entry")).isEqualTo(1);
        assertThat(count("vocabulary_sense")).isEqualTo(2);
        assertThat(count("vocabulary_sense_context")).isEqualTo(3);
        assertThat(count("vocabulary_pronunciation")).isEqualTo(2);
        assertThat(count("vocabulary_import_record")).isEqualTo(4);
        // Changed source bytes produce a new audit batch without overwriting prior senses.
        service.importFiles(List.of(file("first.csv", "B1", "3", row("bank", "", "nhà băng", "Money", "noun"))));
        assertThat(count("vocabulary_import_batch")).isEqualTo(3);
        assertThat(count("vocabulary_sense")).isEqualTo(3);
    }

    @Test void rollsBackAllFilesIfALaterRecordViolatesTheSchema() {
        var good = file("first.csv", "B1", "1", row("good", "", "tốt", "Topic", "adjective"));
        var bad = file("second.csv", "A1", "2", row("bad", "", "xấu", "Topic", "adjective"));
        assertThatThrownBy(() -> service.importFiles(List.of(good, bad))).isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
        for (String table : List.of("vocabulary_source", "vocabulary_entry", "vocabulary_sense", "vocabulary_import_batch", "vocabulary_import_record")) {
            assertThat(count(table)).describedAs(table).isZero();
        }
    }

    @Test void simultaneousReplaysSerializeWithoutDuplicateBatches() throws Exception {
        var input = List.of(file("concurrent.csv", "B1", "1", row("word", "", "từ", "Topic", "noun")));
        var pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        var start = new java.util.concurrent.CountDownLatch(1);
        try {
            var first = pool.submit(() -> { start.await(); return service.importFiles(input); });
            var second = pool.submit(() -> { start.await(); return service.importFiles(input); });
            start.countDown();
            var results = List.of(first.get(10, java.util.concurrent.TimeUnit.SECONDS), second.get(10, java.util.concurrent.TimeUnit.SECONDS));
            assertThat(results.stream().flatMap(result -> result.batches().stream()).filter(VocabularyImportService.BatchResult::replayed).count()).isEqualTo(1);
            assertThat(count("vocabulary_import_batch")).isEqualTo(1);
            assertThat(count("vocabulary_import_record")).isEqualTo(1);
        } finally { pool.shutdownNow(); }
    }

    @Test void v8UpgradePreservesExistingLearningContentAndAddsAnEmptyVocabularyCatalog() {
        var ds = new DriverManagerDataSource("jdbc:h2:mem:v8-v9-" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1", "sa", "");
        Flyway.configure().dataSource(ds).locations("classpath:db/migration").target("8").load().migrate();
        var prior = new JdbcTemplate(ds);
        UUID question = UUID.randomUUID();
        prior.update("INSERT INTO learning_question_version(id,question_key,revision,area,english_level,knowledge_key,knowledge_title,approved,definition_json) VALUES (?,'existing',1,'VOCABULARY','B2','existing','Existing',TRUE,'{}')", question);
        var upgrade = Flyway.configure().dataSource(ds).locations("classpath:db/migration").load();
        upgrade.migrate();
        assertThat(upgrade.info().current().getVersion().toString()).isEqualTo("10");
        assertThat(prior.queryForObject("SELECT definition_json FROM learning_question_version WHERE id=?", String.class, question)).isEqualTo("{}");
        assertThat(prior.queryForObject("SELECT COUNT(*) FROM vocabulary_entry", Integer.class)).isZero();
        assertThat(upgrade.validateWithResult().validationSuccessful).isTrue();
    }

    private VocabularyCsvNormalizer.Row row(String word, String ipa, String meaning, String topic, String pos) {
        return new VocabularyCsvNormalizer.Row(word, ipa, meaning, topic, pos, List.of());
    }

    private VocabularyImportFiles.File file(String name, String level, String hash, VocabularyCsvNormalizer.Row... rows) {
        var records = new java.util.ArrayList<VocabularyImportFiles.Record>();
        for (int i = 0; i < rows.length; i++) { records.add(new VocabularyImportFiles.Record(i + 1, "[]", "[]", rows[i])); }
        return new VocabularyImportFiles.File(name, level, hash, records);
    }

    private long count(String table) { return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Long.class); }
}
