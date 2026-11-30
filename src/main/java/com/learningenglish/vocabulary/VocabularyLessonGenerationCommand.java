package com.learningenglish.vocabulary;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.learningenglish.account.EnglishLevel;
import com.learningenglish.learning.QuestionCodec;
import com.learningenglish.learning.QuestionGrader;
import com.learningenglish.learning.LearningContentAuthoringService;
import com.learningenglish.vocabulary.VocabularyLessonGenerator.Specification;
import org.flywaydb.core.Flyway;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/** Standalone operator tool. No HTTP server, learner privileges, API keys or external AI service. */
public final class VocabularyLessonGenerationCommand {
    private VocabularyLessonGenerationCommand() { }

    public static void main(String[] args) {
        if (args.length == 1 && args[0].equals("--help")) {
            System.out.println("topics|preview|generate|show|publish [--level B1] [--topic-id UUID] [--limit 20] [--lesson-size 10] [--request-id UUID] [--reviewed-hash SHA256] [--output NEW_FILE] [--migrate]");
            return;
        }
        try {
            if (args.length == 0) { throw new IllegalArgumentException("Select an action; see --help."); }
            String action = args[0];
            Map<String, String> flags = parse(action, args);
            Path output = flags.containsKey("output") ? Path.of(flags.get("output")).toAbsolutePath() : null;
            if (output != null && (Files.exists(output) || !Files.isDirectory(output.getParent()))) {
                throw new IllegalArgumentException("Output must be a new file in an existing directory.");
            }
            EnglishLevel level = EnglishLevel.valueOf(flags.getOrDefault("level", "B1"));
            Specification specification = new Specification(level, uuid(flags, "topic-id", false),
                    Integer.parseInt(flags.getOrDefault("limit", "20")), Integer.parseInt(flags.getOrDefault("lesson-size", "10")));
            UUID requestId = uuid(flags, "request-id", Set.of("generate", "show", "publish").contains(action));
            String reviewedHash = flags.get("reviewed-hash");
            if (action.equals("publish") && (reviewedHash == null || !reviewedHash.matches("[a-f0-9]{64}"))) {
                throw new IllegalArgumentException("Publish requires the reviewed content hash.");
            }
            var ds = new DriverManagerDataSource(required("DB_URL"), required("DB_USERNAME"), required("DB_PASSWORD"));
            if (!ds.getUrl().startsWith("jdbc:postgresql:")) { throw new IllegalArgumentException("Configure PostgreSQL DB_* explicitly."); }
            var flyway = Flyway.configure().dataSource(ds).locations("classpath:db/migration").cleanDisabled(true).validateOnMigrate(true).load();
            if (flags.containsKey("migrate")) { flyway.migrate(); }
            else {
                flyway.validate();
                if (flyway.info().current() == null || flyway.info().pending().length != 0) {
                    throw new IllegalArgumentException("Migrate to the current schema before running this command.");
                }
            }
            var mapper = new ObjectMapper();
            var service = new VocabularyLessonGenerationService(new JdbcTemplate(ds), new DataSourceTransactionManager(ds),
                    mapper, new VocabularyLessonGenerator(), new LearningContentAuthoringService(new JdbcTemplate(ds), mapper, new QuestionCodec(mapper), new QuestionGrader()));
            Object result = switch (action) {
                case "topics" -> service.topics(level);
                case "preview" -> service.preview(specification);
                case "generate" -> service.generate(requestId, specification);
                case "show" -> service.show(requestId);
                case "publish" -> service.publish(requestId, reviewedHash);
                default -> throw new IllegalArgumentException("Unsupported action.");
            };
            String json = mapper.writerWithDefaultPrettyPrinter().writeValueAsString(result);
            if (output == null) { System.out.println(json); }
            else {
                Files.writeString(output, json + System.lineSeparator(), StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
                System.out.println("Operator report saved: " + output.getFileName());
            }
        } catch (Exception failure) {
            // Do not print JDBC exceptions/credentials. A report write can fail after a successful DB commit.
            System.err.println("Vocabulary generation command failed (" + failure.getClass().getSimpleName()
                    + "). Inspect arguments, new output path, CSV eligibility, schema or DB access privately. Use show with the same request-id to check a possibly committed operation.");
            System.exit(1);
        }
    }

    static Map<String, String> parse(String action, String[] args) {
        Set<String> allowed = switch (action) {
            case "topics" -> Set.of("level", "output", "migrate");
            case "preview" -> Set.of("level", "topic-id", "limit", "lesson-size", "output", "migrate");
            case "generate" -> Set.of("level", "topic-id", "limit", "lesson-size", "request-id", "output", "migrate");
            case "show" -> Set.of("request-id", "output", "migrate");
            case "publish" -> Set.of("request-id", "reviewed-hash", "output", "migrate");
            default -> throw new IllegalArgumentException("Unsupported action.");
        };
        var result = new LinkedHashMap<String, String>();
        for (int index = 1; index < args.length; index++) {
            String key = args[index];
            if (!key.startsWith("--") || !allowed.contains(key.substring(2))) { throw new IllegalArgumentException("Unsupported flag."); }
            key = key.substring(2);
            if (result.containsKey(key)) { throw new IllegalArgumentException("Duplicate flag."); }
            if (key.equals("migrate")) { result.put(key, "true"); }
            else {
                if (++index >= args.length || args[index].startsWith("--")) { throw new IllegalArgumentException("Flag needs a value."); }
                result.put(key, args[index]);
            }
        }
        return result;
    }

    private static UUID uuid(Map<String, String> flags, String name, boolean required) {
        if (required && !flags.containsKey(name)) { throw new IllegalArgumentException("Missing UUID flag."); }
        return flags.containsKey(name) ? UUID.fromString(flags.get(name)) : null;
    }
    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) { throw new IllegalArgumentException("Missing DB environment variable."); }
        return value;
    }
}
