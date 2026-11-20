package com.learningenglish.match;

import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.*;

@Entity
@Table(name = "match_answer")
public class MatchAnswer {
    @Id private UUID id;
    @Column(name = "room_id", nullable = false) private UUID roomId;
    @Column(name = "account_id", nullable = false) private UUID accountId;
    @Column(nullable = false) private int position;
    @Column(name = "request_id", nullable = false) private UUID requestId;
    @Column(name = "question_version_id", nullable = false) private UUID questionVersionId;
    @Column(nullable = false) private boolean correct;
    @Column(name = "elapsed_millis", nullable = false) private long elapsedMillis;
    @Column(name = "submitted_at", nullable = false) private Instant submittedAt;
    @Column(name = "answer_json", nullable = false, columnDefinition = "text") private String answerJson;
    @Column(name = "receipt_json", nullable = false, columnDefinition = "text") private String receiptJson;
    protected MatchAnswer() { }
    public MatchAnswer(UUID room, UUID owner, int position, UUID request, UUID version, boolean correct,
            long elapsed, Instant at, String answer, String receipt) {
        id = UUID.randomUUID(); roomId = room; accountId = owner; this.position = position; requestId = request;
        questionVersionId = version; this.correct = correct; elapsedMillis = elapsed; submittedAt = at;
        answerJson = answer; receiptJson = receipt;
    }
    public UUID getId() { return id; }
    public UUID getAccountId() { return accountId; }
    public int getPosition() { return position; }
    public UUID getQuestionVersionId() { return questionVersionId; }
    public boolean isCorrect() { return correct; }
    public long getElapsedMillis() { return elapsedMillis; }
    public Instant getSubmittedAt() { return submittedAt; }
    public String getAnswerJson() { return answerJson; }
    public String getReceiptJson() { return receiptJson; }
}
