package com.learningenglish.learning;

import java.time.Instant;
import java.sql.Timestamp;
import java.util.UUID;
import com.learningenglish.account.AccountService;
import com.learningenglish.learning.LearningDtos.Note;
import com.learningenglish.shared.error.ResourceNotFoundException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** One private note per learner and lesson; it survives new attempts and hidden lessons. */
@Service
@Transactional(readOnly = true)
public class LessonNoteService {
    private final JdbcTemplate jdbc;
    private final AccountService accounts;
    public LessonNoteService(JdbcTemplate jdbc, AccountService accounts) { this.jdbc = jdbc; this.accounts = accounts; }

    public Note get(UUID owner, UUID lessonId) {
        lesson(lessonId);
        return jdbc.query("SELECT body,updated_at FROM learning_lesson_note WHERE account_id=? AND lesson_id=?",
                (rs, row) -> new Note(lessonId, rs.getString("body"), rs.getTimestamp("updated_at").toInstant()), owner, lessonId)
                .stream().findFirst().orElseGet(() -> new Note(lessonId, "", null));
    }

    @Transactional
    public Note save(UUID owner, UUID lessonId, String body) {
        // The profile lock serializes the first save from two open tabs.
        accounts.lockProfileForLearningWrite(owner);
        lesson(lessonId);
        if (body.isBlank()) {
            jdbc.update("DELETE FROM learning_lesson_note WHERE account_id=? AND lesson_id=?", owner, lessonId);
            return new Note(lessonId, "", null);
        }
        Timestamp now = Timestamp.from(Instant.now());
        if (jdbc.update("UPDATE learning_lesson_note SET body=?,updated_at=? WHERE account_id=? AND lesson_id=?", body, now, owner, lessonId) == 0) {
            jdbc.update("INSERT INTO learning_lesson_note(account_id,lesson_id,body,updated_at) VALUES (?,?,?,?)", owner, lessonId, body, now);
        }
        return new Note(lessonId, body, now.toInstant());
    }

    private void lesson(UUID id) {
        if (jdbc.queryForObject("SELECT COUNT(*) FROM learning_lesson WHERE id=?", Integer.class, id) == 0) {
            throw new ResourceNotFoundException("Lesson not found.");
        }
    }
}
