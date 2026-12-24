package com.learningenglish.vocabulary;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Set;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flywaydb.core.Flyway;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/** Standalone operator command; does not start HTTP, authentication or scheduled workers. */
public final class VocabularyCollocationImportCommand {
    private VocabularyCollocationImportCommand() { }

    public static void main(String[] args) {
        if (args.length < 1 || args.length > 2 || (args.length == 2 && !Set.of("--migrate", "--check").contains(args[1]))) {
            System.err.println("Usage: VocabularyCollocationImportCommand <csv-file> [--check|--migrate]");
            System.exit(1);
        }
        String option = args.length == 2 ? args[1] : "";
        VocabularyCollocationFile file = null;
        try { file = VocabularyCollocationFile.read(Path.of(args[0])); }
        catch (IOException | RuntimeException invalid) {
            // Raised before any connection exists, so the message cannot contain credentials.
            System.err.println("Collocation CSV rejected: " + invalid.getMessage());
            System.exit(1);
        }
        System.out.printf("%s: source=%s, license=%s, collocations=%d%n",
                file.name(), file.sourceKey(), file.licenseCode(), file.rows().size());
        if (option.equals("--check")) { return; }
        try {
            var datasource = new DriverManagerDataSource(required("DB_URL"), required("DB_USERNAME"), required("DB_PASSWORD"));
            if (!datasource.getUrl().startsWith("jdbc:postgresql:")) {
                throw new IllegalArgumentException("Operator imports require an explicitly configured PostgreSQL database.");
            }
            var flyway = Flyway.configure().dataSource(datasource).locations("classpath:db/migration")
                    .cleanDisabled(true).validateOnMigrate(true).load();
            if (option.equals("--migrate")) { flyway.migrate(); }
            else {
                flyway.validate();
                if (flyway.info().current() == null || flyway.info().pending().length != 0) {
                    throw new IllegalStateException("Database must be migrated to the current schema first; inspect and explicitly use --migrate when authorized.");
                }
            }
            var result = new VocabularyImportService(new JdbcTemplate(datasource), new DataSourceTransactionManager(datasource),
                    new ObjectMapper()).importCollocations(file);
            System.out.printf("inserted=%d, unchanged=%d%n", result.inserted(), result.unchanged());
        } catch (Exception failure) {
            // JDBC exception chains may contain connection credentials; do not print them.
            System.err.println("Collocation import failed (" + failure.getClass().getSimpleName()
                    + "). Check schema version, DB access and conflicts privately; no partial data is committed.");
            System.exit(1);
        }
    }

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) { throw new IllegalArgumentException("Missing " + name + "."); }
        return value;
    }
}
