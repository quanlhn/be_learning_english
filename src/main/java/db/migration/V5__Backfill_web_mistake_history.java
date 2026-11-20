package db.migration;

import java.nio.charset.StandardCharsets;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/** Add history for every V3-era wrong web submission without changing its existing queue/count/schedule. */
public class V5__Backfill_web_mistake_history extends BaseJavaMigration {
    @Override
    public void migrate(Context context) throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        String query = "SELECT s.id, s.account_id, s.question_version_id, s.result_json, r.id AS review_item_id, a.lesson_id "
                + "FROM learning_submission s JOIN learning_question_version q ON q.id=s.question_version_id "
                + "JOIN learning_attempt a ON a.id=s.attempt_id "
                + "JOIN review_item r ON r.account_id=s.account_id AND r.knowledge_key=q.knowledge_key";
        String insert = "INSERT INTO review_history (id,account_id,review_item_id,source,source_event_id,"
                + "question_version_id,lesson_id,occurred_at,outcome,hint_used,next_due_at,payload_json) "
                + "VALUES (?,?,?,'WEB_LESSON',?,?,?,?,'WRONG',FALSE,?,?)";
        try (var statement = context.getConnection().createStatement(); var rows = statement.executeQuery(query);
                PreparedStatement write = context.getConnection().prepareStatement(insert)) {
            while (rows.next()) {
                JsonNode result;
                Instant at;
                try {
                    result = mapper.readTree(rows.getString("result_json"));
                    if (!result.path("graded").asBoolean() || !result.path("correct").isBoolean()
                            || result.path("correct").asBoolean()) { continue; }
                    at = Instant.parse(result.path("submittedAt").asText());
                } catch (Exception invalid) {
                    throw new java.sql.SQLException("Cannot backfill a stored learning response; inspect migration data privately.");
                }
                UUID event = rows.getObject("id", UUID.class);
                write.setObject(1, UUID.nameUUIDFromBytes(("WEB_LESSON:" + event).getBytes(StandardCharsets.UTF_8)));
                write.setObject(2, rows.getObject("account_id", UUID.class));
                write.setObject(3, rows.getObject("review_item_id", UUID.class));
                write.setObject(4, event);
                write.setObject(5, rows.getObject("question_version_id", UUID.class));
                write.setObject(6, rows.getObject("lesson_id", UUID.class));
                write.setTimestamp(7, Timestamp.from(at));
                write.setTimestamp(8, Timestamp.from(at));
                write.setString(9, rows.getString("result_json"));
                write.executeUpdate();
            }
        }
    }
}
