package com.learningenglish.learning;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.learningenglish.account.EnglishLevel;
import com.learningenglish.account.StudyArea;
import jakarta.persistence.*;

@Entity
@Table(name = "learning_attempt")
public class LearningAttempt {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "account_id", nullable = false, updatable = false)
    private UUID accountId;
    @Column(name = "lesson_id", nullable = false, updatable = false)
    private UUID lessonId;
    @Column(name = "start_request_id", nullable = false, updatable = false)
    private UUID startRequestId;
    @Column(name = "lesson_title", nullable = false, updatable = false, length = 160)
    private String lessonTitle;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private StudyArea area;
    @Enumerated(EnumType.STRING)
    @Column(name = "english_level", nullable = false, updatable = false, length = 2)
    private EnglishLevel level;
    @Column(name = "started_at", nullable = false, updatable = false)
    private Instant startedAt;
    @Column(name = "answered_count", nullable = false)
    private int answeredCount;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AttemptStatus status;
    @ElementCollection
    @org.hibernate.annotations.BatchSize(size = 50)
    @CollectionTable(name = "learning_attempt_question", joinColumns = @JoinColumn(name = "attempt_id"))
    @OrderColumn(name = "position")
    @Column(name = "question_version_id", nullable = false)
    private List<UUID> questionVersionIds = new ArrayList<>();

    protected LearningAttempt() { }

    public LearningAttempt(UUID accountId, UUID startRequestId, LearningLesson lesson) {
        this.accountId = accountId;
        this.startRequestId = startRequestId;
        this.lessonId = lesson.getId();
        this.lessonTitle = lesson.getTitle();
        this.area = lesson.getArea();
        this.level = lesson.getLevel();
        this.startedAt = Instant.now();
        this.status = AttemptStatus.IN_PROGRESS;
        this.questionVersionIds.addAll(lesson.getQuestionVersionIds());
    }

    public void advance() {
        answeredCount++;
        if (answeredCount == questionVersionIds.size()) { status = AttemptStatus.COMPLETED; }
    }

    public Long getId() { return id; }
    public UUID getAccountId() { return accountId; }
    public UUID getLessonId() { return lessonId; }
    public String getLessonTitle() { return lessonTitle; }
    public StudyArea getArea() { return area; }
    public EnglishLevel getLevel() { return level; }
    public Instant getStartedAt() { return startedAt; }
    public int getAnsweredCount() { return answeredCount; }
    public AttemptStatus getStatus() { return status; }
    public List<UUID> getQuestionVersionIds() { return List.copyOf(questionVersionIds); }
}
