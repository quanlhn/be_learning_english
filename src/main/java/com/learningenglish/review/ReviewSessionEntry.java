package com.learningenglish.review;

import java.util.UUID;
import jakarta.persistence.*;

@Entity
@Table(name = "review_session_entry")
public class ReviewSessionEntry {
    @Id private UUID id;
    @Column(name = "session_id", nullable = false) private Long sessionId;
    @Column(nullable = false) private int position;
    @Column(name = "review_item_id", nullable = false) private UUID reviewItemId;
    @Column(name = "question_version_id", nullable = false) private UUID questionVersionId;
    @Column(name = "lesson_id") private UUID lessonId;
    @Column(name = "hint_used", nullable = false) private boolean hintUsed;
    protected ReviewSessionEntry() { }
    public ReviewSessionEntry(long session, int position, ReviewItem item, UUID version) {
        id = UUID.randomUUID(); sessionId = session; this.position = position; reviewItemId = item.getId();
        questionVersionId = version; lessonId = item.getLessonId();
    }
    public void useHint() { hintUsed = true; }
    public UUID getReviewItemId() { return reviewItemId; }
    public UUID getQuestionVersionId() { return questionVersionId; }
    public UUID getLessonId() { return lessonId; }
    public int getPosition() { return position; }
    public boolean isHintUsed() { return hintUsed; }
}
