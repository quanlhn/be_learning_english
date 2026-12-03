package com.learningenglish.authoring;

import org.flywaydb.core.Flyway;

/** Operator-only schema preparation; no HTTP server, workers, users or content are created. */
public final class QuestionPackSchemaCommand {
    private QuestionPackSchemaCommand() { }
    public static void main(String[] args) {
        try {
            if(args.length!=1 || !args[0].equals("--migrate")) {
                throw new IllegalArgumentException("Explicit --migrate is required after a verified database backup.");
            }
            String url=required("DB_URL");
            if(!url.matches("jdbc:postgresql://(127\\.0\\.0\\.1|localhost):[0-9]+/learning_english(\\?.*)?")) {
                throw new IllegalArgumentException("Only the local learning_english database is supported.");
            }
            var flyway=Flyway.configure().dataSource(url,required("DB_USERNAME"),required("DB_PASSWORD"))
                    .locations("classpath:db/migration").cleanDisabled(true).validateOnMigrate(true).load();
            flyway.migrate();
            flyway.validate();
            if(flyway.info().pending().length!=0) { throw new IllegalStateException("Pending migrations remain."); }
            System.out.println("Question pack schema is ready; no account or content changes performed.");
        } catch(Exception failure) {
            // Database exception chains can contain connection details: never print them.
            System.err.println("Schema preparation failed ("+failure.getClass().getSimpleName()+"). Inspect schema/access privately; do not repair checksums or reset the database.");
            System.exit(1);
        }
    }
    private static String required(String key) {
        String value=System.getenv(key);
        if(value==null || value.isBlank()) { throw new IllegalArgumentException("Missing database configuration."); }
        return value;
    }
}
