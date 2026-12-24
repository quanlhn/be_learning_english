package com.learningenglish.vocabulary;

import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.learningenglish.vocabulary.VocabularyCollocationFile.Row;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import static org.assertj.core.api.Assertions.*;

class VocabularyCollocationImportIT {
    private static final Row STUDY = new Row(1, "conduct a study", "conduct", "verb", "study", "noun", "verb", null);
    private static final Row RELATED = new Row(2, "closely related", "closely", "adverb", "related", "past_participle", "adjective", "closely related (to)");
    private DriverManagerDataSource ds;
    private JdbcTemplate jdbc;
    private VocabularyImportService service;

    @BeforeEach void setup() {
        ds = new DriverManagerDataSource("jdbc:h2:mem:collocation-" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1", "sa", "");
        migrate(null);
        jdbc = new JdbcTemplate(ds);
        service = new VocabularyImportService(jdbc, new DataSourceTransactionManager(ds), new ObjectMapper());
    }

    @Test void importsEntriesWithoutSensesAndReplaysWithoutWrites() {
        assertThat(service.importCollocations(file("acl", STUDY, RELATED))).isEqualTo(new VocabularyImportService.CollocationResult(2, 0));
        assertThat(service.importCollocations(file("acl", STUDY, RELATED))).isEqualTo(new VocabularyImportService.CollocationResult(0, 2));
        assertThat(count("vocabulary_entry")).isEqualTo(2);
        assertThat(count("vocabulary_collocation")).isEqualTo(2);
        assertThat(count("vocabulary_sense")).isZero();
        assertThat(jdbc.queryForObject("SELECT license_code FROM vocabulary_source WHERE source_key='acl'", String.class)).isEqualTo("UNVERIFIED");
        assertThat(jdbc.queryForList("SELECT e.headword FROM vocabulary_collocation c JOIN vocabulary_entry e ON e.id=c.entry_id WHERE c.word_2='study' AND c.pattern IS NULL", String.class))
                .containsExactly("conduct a study");
    }

    @Test void sharesAnEntryWithTheMeaningImporterInEitherOrder() {
        service.importFiles(List.of(meaning("b1.csv", "conduct a study", "tiến hành một nghiên cứu")));
        service.importCollocations(file("acl", STUDY, RELATED));
        service.importFiles(List.of(meaning("b2.csv", "closely related", "có liên quan chặt chẽ")));
        assertThat(count("vocabulary_entry")).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM vocabulary_collocation c JOIN vocabulary_sense s ON s.entry_id=c.entry_id", Integer.class)).isEqualTo(2);
    }

    @Test void rejectsChangedContentAndRollsBackTheWholeFile() {
        service.importCollocations(file("acl", STUDY));
        var changed = new Row(1, "conduct a study", "conduct", "verb", "study", "noun", "verb", "conduct a study (of)");
        assertThatThrownBy(() -> service.importCollocations(file("acl", RELATED, changed))).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> service.importCollocations(file("other", RELATED, STUDY))).isInstanceOf(IllegalStateException.class);
        var reusedNumber = new Row(1, "conduct research", "conduct", "verb", "research", "noun", "verb", null);
        assertThatThrownBy(() -> service.importCollocations(file("acl", RELATED, reusedNumber)))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
        assertThat(count("vocabulary_entry")).isEqualTo(1);
        assertThat(count("vocabulary_collocation")).isEqualTo(1);
        assertThat(count("vocabulary_source")).isEqualTo(1);
    }

    @Test void v13UpgradeKeepsTheExistingCatalogAndAddsAnEmptyTable() {
        ds = new DriverManagerDataSource("jdbc:h2:mem:v13-v14-" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1", "sa", "");
        migrate("13");
        jdbc = new JdbcTemplate(ds);
        new VocabularyImportService(jdbc, new DataSourceTransactionManager(ds), new ObjectMapper())
                .importFiles(List.of(meaning("b1.csv", "bank", "ngân hàng")));
        migrate(null);
        assertThat(count("vocabulary_sense")).isEqualTo(1);
        assertThat(count("vocabulary_collocation")).isZero();
    }

    private void migrate(String target) {
        var configuration = Flyway.configure().dataSource(ds).locations("classpath:db/migration");
        if (target != null) { configuration.target(target); }
        configuration.load().migrate();
    }

    private VocabularyCollocationFile file(String source, Row... rows) {
        return new VocabularyCollocationFile("input.csv", source, "UNVERIFIED", List.of(rows));
    }

    private VocabularyImportFiles.File meaning(String name, String headword, String meaning) {
        var row = new VocabularyCsvNormalizer.Row(headword, "", meaning, "Topic", "verb", List.of());
        return new VocabularyImportFiles.File(name, "B1", name, List.of(new VocabularyImportFiles.Record(1, "[]", "[]", row)));
    }

    private long count(String table) { return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Long.class); }
}
