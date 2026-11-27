package com.learningenglish.learning;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import com.learningenglish.account.EnglishLevel;
import com.learningenglish.account.StudyArea;

public interface QuestionVersionRepository extends JpaRepository<QuestionVersion, UUID> {
    @org.springframework.data.jpa.repository.Query("select distinct q.knowledgeKey from LearningSubmission s, QuestionVersion q where s.accountId=:owner and s.questionVersionId=q.id")
    List<String> learnedKnowledge(UUID owner);
    List<QuestionVersion> findByKnowledgeKeyAndAreaAndLevelAndApprovedTrueOrderByRevisionDescIdAsc(
            String knowledgeKey, StudyArea area, EnglishLevel level, org.springframework.data.domain.Pageable page);
    List<QuestionVersion> findByAreaAndLevelAndApprovedTrueOrderByIdAsc(StudyArea area, EnglishLevel level,
            org.springframework.data.domain.Pageable page);
}
