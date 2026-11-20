package com.learningenglish.review;

import java.time.Instant;
import java.util.UUID;
import com.learningenglish.account.EnglishLevel;
import com.learningenglish.account.StudyArea;

/** Internal contract for atomically recording a graded mistake from a learning transaction. */
public record MistakeSource(String knowledgeKey, String knowledgeTitle, StudyArea area, EnglishLevel level,
        UUID lessonId, UUID questionVersionId, UUID submissionId, Instant occurredAt, ReviewSource source,
        com.learningenglish.learning.LearningDtos.Answer answer, com.learningenglish.learning.LearningDtos.Feedback feedback) {
    public MistakeSource(String knowledgeKey, String knowledgeTitle, StudyArea area, EnglishLevel level,
            UUID lessonId, UUID questionVersionId, UUID submissionId, Instant occurredAt) {
        this(knowledgeKey, knowledgeTitle, area, level, lessonId, questionVersionId, submissionId, occurredAt,
                ReviewSource.WEB_LESSON, null, null);
    }
}
