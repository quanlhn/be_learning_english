package com.learningenglish.vocabulary;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flywaydb.core.Flyway;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/** Standalone operator command; the directory holds topic_map.csv, vocab-v1__*.csv and optionally assigned_topics.csv. */
public final class VocabularyV1ImportCommand {
    private VocabularyV1ImportCommand() { }

    public static void main(String[] args) {
        if (args.length < 1 || args.length > 2 || (args.length == 2 && !Set.of("--migrate", "--check").contains(args[1]))) {
            System.err.println("Usage: VocabularyV1ImportCommand <directory> [--check|--migrate]");
            System.exit(1);
        }
        String option = args.length == 2 ? args[1] : "";
        VocabularyTopicFile topics = null;
        List<VocabularyV1File> files = new ArrayList<>();
        Map<String, String> assigned = new HashMap<>();
        try {
            Path directory = Path.of(args[0]);
            topics = VocabularyTopicFile.read(directory.resolve("topic_map.csv"));
            assigned = assigned(directory.resolve("assigned_topics.csv"));
            List<Path> paths;
            try (var list = Files.list(directory)) { paths = list.filter(path -> path.getFileName().toString().matches("vocab-v1__.+\\.csv")).sorted().toList(); }
            for (Path path : paths) {
                try { files.add(VocabularyV1File.read(path)); }
                catch (IOException invalid) { throw new IOException(path.getFileName() + ": " + invalid.getMessage(), invalid); }
            }
            if (files.isEmpty()) { throw new IOException("No vocab-v1__*.csv file found."); }
        } catch (IOException | RuntimeException invalid) {
            // Raised before any connection exists, so the message cannot contain credentials.
            System.err.println("Vocabulary files rejected: " + invalid.getMessage());
            System.exit(1);
        }
        files.forEach(file -> System.out.printf("%s: source=%s, senses=%d%n", file.name(), file.sourceKey(), file.rows().size()));
        if (option.equals("--check")) { return; }
        try {
            // Without rewriting, PostgreSQL gets one round trip per row; the setting only affects this connection.
            String url = required("DB_URL");
            if (!url.startsWith("jdbc:postgresql:")) { throw new IllegalArgumentException("Operator imports require PostgreSQL."); }
            var datasource = new DriverManagerDataSource(url + (url.contains("?") ? "&" : "?") + "reWriteBatchedInserts=true", required("DB_USERNAME"), required("DB_PASSWORD"));
            var flyway = Flyway.configure().dataSource(datasource).locations("classpath:db/migration").cleanDisabled(true).validateOnMigrate(true).load();
            if (option.equals("--migrate")) { flyway.migrate(); }
            else {
                flyway.validate();
                if (flyway.info().current() == null || flyway.info().pending().length != 0) { throw new IllegalStateException("Database schema is not current."); }
            }
            var service = new VocabularyV1ImportService(new JdbcTemplate(datasource), new DataSourceTransactionManager(datasource), new ObjectMapper());
            for (var result : service.importAll(topics, files, assigned)) { System.out.println(result); }
        } catch (Exception failure) {
            // JDBC exception chains may contain connection credentials; do not print them.
            System.err.println("Vocabulary import failed (" + failure.getClass().getSimpleName()
                    + "). Check schema version, DB access and conflicts privately; no partial data is committed.");
            System.exit(1);
        }
    }

    private static Map<String, String> assigned(Path path) throws IOException {
        Map<String, String> result = new HashMap<>();
        if (!Files.exists(path)) { return result; }
        for (var record : VocabularyV1File.records(VocabularyV1File.bytes(path), List.of("headword", "topic_key"))) {
            result.put(VocabularyV1File.required(record.fields(), "headword", 500, record.number()), VocabularyV1File.required(record.fields(), "topic_key", 100, record.number()));
        }
        return result;
    }
    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) { throw new IllegalArgumentException("Missing " + name + "."); }
        return value;
    }
}
