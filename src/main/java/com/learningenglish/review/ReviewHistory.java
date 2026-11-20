package com.learningenglish.review;

import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.*;

@Entity
@Table(name = "review_history")
public class ReviewHistory {
    @Id private UUID id;
    @Column(name = "account_id", nullable = false) private UUID accountId;
    @Column(name = "review_item_id", nullable = false) private UUID reviewItemId;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 24) private ReviewSource source;
    @Column(name = "source_event_id", nullable = false) private UUID sourceEventId;
    @Column(name = "question_version_id", nullable = false) private UUID questionVersionId;
    @Column(name = "lesson_id") private UUID lessonId;
    @Column(name = "occurred_at", nullable = false) private Instant occurredAt;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 32) private ReviewOutcome outcome;
    @Column(name = "hint_used", nullable = false) private boolean hintUsed;
    @Column(name = "next_due_at", nullable = false) private Instant nextDueAt;
    @Column(name = "payload_json", nullable = false, columnDefinition = "text") private String payloadJson;
    protected ReviewHistory() { }
    public ReviewHistory(UUID owner, UUID item, ReviewSource source, UUID event, UUID version, UUID lesson,
            Instant at, ReviewOutcome outcome, boolean hint, Instant nextDue, String payload) {
        id = UUID.randomUUID(); accountId = owner; reviewItemId = item; this.source = source; sourceEventId = event;
        questionVersionId = version; lessonId = lesson; occurredAt = at; this.outcome = outcome; hintUsed = hint;
        nextDueAt = nextDue; payloadJson = payload;
    }
    public UUID getId() { return id; }
    public ReviewSource getSource() { return source; }
    public UUID getSourceEventId() { return sourceEventId; }
    public UUID getQuestionVersionId() { return questionVersionId; }
    public UUID getLessonId() { return lessonId; }
    public Instant getOccurredAt() { return occurredAt; }
    public ReviewOutcome getOutcome() { return outcome; }
    public boolean isHintUsed() { return hintUsed; }
    public Instant getNextDueAt() { return nextDueAt; }
    public String getPayloadJson() { return payloadJson; }
}
