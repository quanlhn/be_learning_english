package com.learningenglish.learning;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import com.learningenglish.account.EnglishLevel;
import com.learningenglish.account.StudyArea;

public interface QuestionVersionRepository extends JpaRepository<QuestionVersion, UUID> {
    @org.springframework.data.jpa.repository.Query("select distinct q.knowledgeKey from LearningSubmission s, QuestionVersion q where s.accountId=:owner and s.questionVersionId=q.id")
    List<String> learnedKnowledge(UUID owner);
    List<QuestionVersion> findByKnowledgeKeyAndAreaAndLevelAndApprovedTrueAndRetiredFalseOrderByRevisionDescIdAsc(
            String knowledgeKey, StudyArea area, EnglishLevel level, org.springframework.data.domain.Pageable page);
    /** Matches fall back to retired questions only when current ones are too few or too long for a timed round. */
    @org.springframework.data.jpa.repository.Query("select q.id from QuestionVersion q where q.area=:area and q.level=:level and q.retired=:retired and q.approved=true and q.learnerVisible=true")
    List<UUID> selectableIds(StudyArea area, EnglishLevel level, boolean retired);
    interface Candidate { UUID getId(); String getKnowledgeKey(); }
    @org.springframework.data.jpa.repository.Query("select q.id as id, q.knowledgeKey as knowledgeKey from QuestionVersion q "
            + "where q.area=:area and q.level=:level and q.retired=false and q.approved=true and q.learnerVisible=true order by q.id")
    List<Candidate> candidates(StudyArea area, EnglishLevel level);
    List<QuestionVersion> findByAreaAndLevelAndApprovedTrueAndRetiredFalseOrderByIdAsc(StudyArea area, EnglishLevel level,
            org.springframework.data.domain.Pageable page);
}
