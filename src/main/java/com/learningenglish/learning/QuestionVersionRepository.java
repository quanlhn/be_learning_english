package com.learningenglish.learning;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import com.learningenglish.account.EnglishLevel;
import com.learningenglish.account.StudyArea;

public interface QuestionVersionRepository extends JpaRepository<QuestionVersion, UUID> {
    List<QuestionVersion> findByKnowledgeKeyAndAreaAndLevelAndApprovedTrueOrderByRevisionDescIdAsc(
            String knowledgeKey, StudyArea area, EnglishLevel level, org.springframework.data.domain.Pageable page);
    List<QuestionVersion> findByAreaAndLevelAndApprovedTrueOrderByIdAsc(StudyArea area, EnglishLevel level,
            org.springframework.data.domain.Pageable page);
}
