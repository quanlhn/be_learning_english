package com.learningenglish.review;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import static org.assertj.core.api.Assertions.assertThat;

class ReviewHistoryMigrationIT {
    @Test void upgradesV3AndBackfillsEveryWrongSubmissionWithoutChangingQueueOrSchedule() throws Exception {
        var ds = new DriverManagerDataSource("jdbc:h2:mem:upgrade-" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1", "sa", "");
        Flyway.configure().dataSource(ds).locations("classpath:db/migration").target("3").load().migrate();
        var jdbc = new JdbcTemplate(ds);
        UUID owner = UUID.randomUUID(), lesson = UUID.randomUUID(), question = UUID.randomUUID(), item = UUID.randomUUID();
        UUID first = UUID.randomUUID(), second = UUID.randomUUID();
        jdbc.update("INSERT INTO learner_account(id,email,password_hash,created_at,version) VALUES (?,?,?,CURRENT_TIMESTAMP,0)",
                owner, "upgrade@example.com", "test-only-hash");
        jdbc.update("INSERT INTO learning_lesson(id,title,objective,topic_key,topic_title,area,english_level,published) VALUES (?,?,?,?,?,'VOCABULARY','B2',TRUE)",
                lesson, "Lesson", "Objective", "topic", "Topic");
        jdbc.update("INSERT INTO learning_question_version(id,question_key,revision,area,english_level,knowledge_key,knowledge_title,approved,definition_json) VALUES (?,?,1,'VOCABULARY','B2','same-knowledge','Knowledge',TRUE,'{}')", question, "original");
        jdbc.update("INSERT INTO learning_lesson_question(lesson_id,position,question_version_id) VALUES (?,0,?)", lesson, question);
        ObjectMapper mapper = new ObjectMapper();
        for (int i = 1; i <= 2; i++) {
            jdbc.update("INSERT INTO learning_attempt(id,account_id,lesson_id,start_request_id,lesson_title,area,english_level,started_at,answered_count,status) VALUES (?,?,?,?,?,'VOCABULARY','B2',CURRENT_TIMESTAMP,1,'COMPLETED')",
                    i, owner, lesson, UUID.randomUUID(), "Lesson");
            jdbc.update("INSERT INTO learning_attempt_question(attempt_id,position,question_version_id) VALUES (?,0,?)", i, question);
            String json = mapper.writeValueAsString(Map.of("graded", true, "correct", false, "submittedAt", "2026-11-01T00:00:0" + i + "Z",
                    "answer", Map.of("text", "do"), "feedback", Map.of("acceptedText", java.util.List.of("make"))));
            jdbc.update("INSERT INTO learning_submission(id,account_id,attempt_id,position,request_id,question_version_id,result_json) VALUES (?,?,?,1,?,?,?)",
                    i == 1 ? first : second, owner, i, UUID.randomUUID(), question, json);
        }
        Instant due = Instant.parse("2026-11-01T00:00:02Z");
        jdbc.update("INSERT INTO review_item(id,account_id,knowledge_key,knowledge_title,area,english_level,lesson_id,question_version_id,last_submission_id,first_wrong_at,last_wrong_at,due_at,wrong_count) VALUES (?,?,'same-knowledge','Knowledge','VOCABULARY','B2',?,?,?,CURRENT_TIMESTAMP,?,?,2)",
                item, owner, lesson, question, second, java.sql.Timestamp.from(due), java.sql.Timestamp.from(due));
        var upgraded = Flyway.configure().dataSource(ds).locations("classpath:db/migration").load();
        upgraded.migrate();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM review_history WHERE account_id=?", Long.class, owner)).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT wrong_count FROM review_item WHERE id=?", Integer.class, item)).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT due_at FROM review_item WHERE id=?", java.sql.Timestamp.class, item).toInstant()).isEqualTo(due);
        assertThat(jdbc.queryForList("SELECT source FROM review_history", String.class)).containsOnly("WEB_LESSON");
        assertThat(upgraded.validateWithResult().validationSuccessful).isTrue();
        assertThat(upgraded.info().current().getVersion().toString()).isEqualTo("10");
    }
}
