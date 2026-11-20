package com.learningenglish.learning;

import java.util.UUID;
import jakarta.persistence.*;

@Entity
@Table(name = "learning_submission")
public class LearningSubmission {
    @Id
    private UUID id;
    @Column(name = "account_id", nullable = false, updatable = false)
    private UUID accountId;
    @Column(name = "attempt_id", nullable = false, updatable = false)
    private Long attemptId;
    @Column(nullable = false, updatable = false)
    private int position;
    @Column(name = "request_id", nullable = false, updatable = false)
    private UUID requestId;
    @Column(name = "question_version_id", nullable = false, updatable = false)
    private UUID questionVersionId;
    @Column(name = "result_json", nullable = false, updatable = false, columnDefinition = "text")
    private String resultJson;

    protected LearningSubmission() { }

    public LearningSubmission(UUID id, UUID accountId, long attemptId, int position, UUID requestId,
            UUID questionVersionId, String resultJson) {
        this.id = id;
        this.accountId = accountId;
        this.attemptId = attemptId;
        this.position = position;
        this.requestId = requestId;
        this.questionVersionId = questionVersionId;
        this.resultJson = resultJson;
    }

    public UUID getId() { return id; }
    public Long getAttemptId() { return attemptId; }
    public int getPosition() { return position; }
    public UUID getQuestionVersionId() { return questionVersionId; }
    public String getResultJson() { return resultJson; }
}
