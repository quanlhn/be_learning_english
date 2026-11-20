package com.learningenglish.review;

import java.time.Instant;
import java.util.UUID;
import com.learningenglish.account.EnglishLevel;
import com.learningenglish.account.StudyArea;
import jakarta.persistence.*;

@Entity
@Table(name = "review_item")
public class ReviewItem {
    @Id
    private UUID id;
    @Column(name = "account_id", nullable = false)
    private UUID accountId;
    @Column(name = "knowledge_key", nullable = false, length = 120)
    private String knowledgeKey;
    @Column(name = "knowledge_title", nullable = false, length = 200)
    private String knowledgeTitle;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StudyArea area;
    @Enumerated(EnumType.STRING)
    @Column(name = "english_level", nullable = false, length = 2)
    private EnglishLevel level;
    @Column(name = "lesson_id")
    private UUID lessonId;
    @Column(name = "question_version_id", nullable = false)
    private UUID questionVersionId;
    @Column(name = "last_submission_id")
    private UUID lastSubmissionId;
    @Column(name = "first_wrong_at", nullable = false)
    private Instant firstWrongAt;
    @Column(name = "last_wrong_at", nullable = false)
    private Instant lastWrongAt;
    @Column(name = "due_at", nullable = false)
    private Instant dueAt;
    @Column(name = "wrong_count", nullable = false)
    private int wrongCount;
    @Enumerated(EnumType.STRING)
    @Column(name = "last_source", nullable = false, length = 24)
    private ReviewSource lastSource;
    @Column(name = "correct_streak", nullable = false)
    private int correctStreak;

    protected ReviewItem() { }

    public ReviewItem(UUID accountId, MistakeSource source) {
        this.id = UUID.randomUUID();
        this.accountId = accountId;
        this.knowledgeKey = source.knowledgeKey();
        this.firstWrongAt = source.occurredAt();
        record(source);
    }

    public void record(MistakeSource source) {
        knowledgeTitle = source.knowledgeTitle();
        area = source.area(); level = source.level(); lessonId = source.lessonId();
        questionVersionId = source.questionVersionId();
        lastSource = source.source();
        lastSubmissionId = lastSource == ReviewSource.WEB_LESSON ? source.submissionId() : null;
        correctStreak = 0;
        lastWrongAt = source.occurredAt(); dueAt = source.occurredAt(); wrongCount++;
    }

    public UUID getId() { return id; }
    public String getKnowledgeKey() { return knowledgeKey; }
    public String getKnowledgeTitle() { return knowledgeTitle; }
    public StudyArea getArea() { return area; }
    public EnglishLevel getLevel() { return level; }
    public UUID getLessonId() { return lessonId; }
    public UUID getQuestionVersionId() { return questionVersionId; }
    public UUID getLastSubmissionId() { return lastSubmissionId; }
    public Instant getFirstWrongAt() { return firstWrongAt; }
    public Instant getLastWrongAt() { return lastWrongAt; }
    public Instant getDueAt() { return dueAt; }
    public int getWrongCount() { return wrongCount; }
    public ReviewSource getLastSource() { return lastSource; }
    public int getCorrectStreak() { return correctStreak; }
    public UUID getAccountId() { return accountId; }
    public void reschedule(Instant nextDue, int streak) { dueAt = nextDue; correctStreak = streak; }
}
