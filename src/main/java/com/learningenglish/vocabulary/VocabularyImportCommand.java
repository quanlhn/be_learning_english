package com.learningenglish.vocabulary;

import java.nio.file.Path;
import java.util.Arrays;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flywaydb.core.Flyway;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/** Standalone operator command; does not start HTTP, authentication or scheduled workers. */
public final class VocabularyImportCommand {
    private VocabularyImportCommand() { }

    public static void main(String[] args) {
        try {
            if (args.length < 1 || args.length > 2 || (args.length == 2 && !java.util.Set.of("--migrate", "--check").contains(args[1]))) {
                System.err.println("Usage: VocabularyImportCommand <csv-directory> [--check|--migrate]");
                throw new IllegalArgumentException("Unsupported arguments.");
            }
            var mapper = new ObjectMapper();
            var files = new VocabularyImportFiles(mapper).readDirectory(Path.of(args[0]));
            if (Arrays.asList(args).contains("--check")) {
                for (var file : files) {
                    System.out.printf("%s: records=%d, nonblank=%d, sha256=%s%n",
                            file.name(), file.records().size(), file.nonblankCount(), file.sha256());
                }
                return;
            }
            var datasource = new DriverManagerDataSource(required("DB_URL"), required("DB_USERNAME"), required("DB_PASSWORD"));
            if (!datasource.getUrl().startsWith("jdbc:postgresql:")) {
                throw new IllegalArgumentException("Operator imports require an explicitly configured PostgreSQL database.");
            }
            var flyway = Flyway.configure().dataSource(datasource).locations("classpath:db/migration")
                    .cleanDisabled(true).validateOnMigrate(true).load();
            if (Arrays.asList(args).contains("--migrate")) { flyway.migrate(); }
            else {
                flyway.validate();
                if (flyway.info().current() == null || !"9".equals(flyway.info().current().getVersion().toString())
                        || flyway.info().pending().length != 0) {
                    throw new IllegalStateException("Database must be migrated to V9 first; inspect and explicitly use --migrate when authorized.");
                }
            }
            var jdbc = new JdbcTemplate(datasource);
            var result = new VocabularyImportService(jdbc, new DataSourceTransactionManager(datasource), mapper).importFiles(files);
            for (var batch : result.batches()) {
                System.out.printf("%s: records=%d, nonblank=%d, replayed=%s, batch=%s%n",
                        batch.file(), batch.records(), batch.nonblank(), batch.replayed(), batch.batchId());
            }
            for (String table : java.util.List.of("vocabulary_entry", "vocabulary_sense", "vocabulary_topic",
                    "vocabulary_sense_context", "vocabulary_pronunciation", "vocabulary_import_record")) {
                System.out.printf("%s=%d%n", table, jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Long.class));
            }
        } catch (Exception failure) {
            // JDBC exception chains may contain connection credentials; do not print them.
            System.err.println("Vocabulary import failed (" + failure.getClass().getSimpleName()
                    + "). Check CSV layout, schema version, DB access and conflicts privately; no partial data batch is committed.");
            System.exit(1);
        }
    }

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) { throw new IllegalArgumentException("Missing " + name + "."); }
        return value;
    }
}
