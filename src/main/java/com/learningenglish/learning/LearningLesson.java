package com.learningenglish.learning;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.learningenglish.account.EnglishLevel;
import com.learningenglish.account.StudyArea;
import jakarta.persistence.*;

@Entity
@Table(name = "learning_lesson")
public class LearningLesson {
    @Id
    private UUID id;
    @Column(nullable = false, length = 160)
    private String title;
    @Column(nullable = false, columnDefinition = "text")
    private String objective;
    @Column(columnDefinition = "text")
    private String example;
    @Column(name = "topic_key", nullable = false, length = 80)
    private String topicKey;
    @Column(name = "topic_title", nullable = false, length = 160)
    private String topicTitle;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StudyArea area;
    @Enumerated(EnumType.STRING)
    @Column(name = "english_level", nullable = false, length = 2)
    private EnglishLevel level;
    @Column(nullable = false)
    private boolean published;
    @Column(name = "theory_json", columnDefinition = "text")
    private String theoryJson;
    @Column(name = "topic_position", nullable = false)
    private int topicPosition = 1000;
    @Column(name = "lesson_position", nullable = false)
    private int lessonPosition = 1000;
    @Column(name = "estimated_minutes")
    private Integer estimatedMinutes;
    @Enumerated(EnumType.STRING)
    @Column(name = "lesson_kind", length = 20)
    private LessonKind kind;
    @Column(name = "parent_topic_key", length = 80)
    private String parentTopicKey;
    @Column(name = "parent_topic_title", length = 160)
    private String parentTopicTitle;
    @Column(name = "topic_group_title", length = 160)
    private String topicGroupTitle;
    @ElementCollection
    @org.hibernate.annotations.BatchSize(size = 50)
    @CollectionTable(name = "learning_lesson_question", joinColumns = @JoinColumn(name = "lesson_id"))
    @OrderColumn(name = "position")
    @Column(name = "question_version_id", nullable = false)
    private List<UUID> questionVersionIds = new ArrayList<>();

    protected LearningLesson() { }

    public LearningLesson(String title, String objective, String example, String topicKey, String topicTitle,
            StudyArea area, EnglishLevel level, boolean published, List<UUID> questionVersionIds) {
        this.id = UUID.randomUUID();
        this.title = title;
        this.objective = objective;
        this.example = example;
        this.topicKey = topicKey;
        this.topicTitle = topicTitle;
        this.area = area;
        this.level = level;
        this.published = published;
        this.questionVersionIds.addAll(questionVersionIds);
    }

    public UUID getId() { return id; }
    public String getTitle() { return title; }
    public String getObjective() { return objective; }
    public String getExample() { return example; }
    public String getTopicKey() { return topicKey; }
    public String getTopicTitle() { return topicTitle; }
    public StudyArea getArea() { return area; }
    public EnglishLevel getLevel() { return level; }
    public String getTheoryJson() { return theoryJson; }
    public int getTopicPosition() { return topicPosition; }
    public int getLessonPosition() { return lessonPosition; }
    public Integer getEstimatedMinutes() { return estimatedMinutes; }
    public LessonKind getKind() { return kind; }
    public String getParentTopicTitle() { return parentTopicTitle; }
    public List<UUID> getQuestionVersionIds() { return List.copyOf(questionVersionIds); }
}
