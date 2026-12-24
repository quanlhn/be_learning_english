package com.learningenglish.learning;

import java.util.UUID;

import com.learningenglish.account.EnglishLevel;
import com.learningenglish.account.StudyArea;
import jakarta.persistence.*;

@Entity
@Table(name = "learning_question_version")
public class QuestionVersion {
    @Id
    private UUID id;
    @Column(name = "question_key", nullable = false, updatable = false, length = 120)
    private String questionKey;
    @Column(nullable = false, updatable = false)
    private int revision;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private StudyArea area;
    @Enumerated(EnumType.STRING)
    @Column(name = "english_level", nullable = false, updatable = false, length = 2)
    private EnglishLevel level;
    @Column(name = "knowledge_key", nullable = false, updatable = false, length = 120)
    private String knowledgeKey;
    @Column(name = "knowledge_title", nullable = false, updatable = false, length = 200)
    private String knowledgeTitle;
    @Column(nullable = false, updatable = false)
    private boolean approved;
    @Column(name="learner_visible",nullable=false,updatable=false)
    private boolean learnerVisible=true;
    @Column(name="retired",nullable=false,updatable=false)
    private boolean retired;
    @Column(name = "definition_json", nullable = false, updatable = false, columnDefinition = "text")
    private String definitionJson;

    protected QuestionVersion() { }

    public QuestionVersion(String questionKey, int revision, StudyArea area, EnglishLevel level,
            String knowledgeKey, String knowledgeTitle, boolean approved, String definitionJson) {
        this.id = UUID.randomUUID();
        this.questionKey = questionKey;
        this.revision = revision;
        this.area = area;
        this.level = level;
        this.knowledgeKey = knowledgeKey;
        this.knowledgeTitle = knowledgeTitle;
        this.approved = approved;
        this.definitionJson = definitionJson;
    }

    public UUID getId() { return id; }
    public StudyArea getArea() { return area; }
    public EnglishLevel getLevel() { return level; }
    public String getKnowledgeKey() { return knowledgeKey; }
    public String getKnowledgeTitle() { return knowledgeTitle; }
    public boolean isApproved() { return approved; }
    public boolean isLearnerVisible() { return learnerVisible; }
    public boolean isRetired() { return retired; }
    public String getDefinitionJson() { return definitionJson; }
}
