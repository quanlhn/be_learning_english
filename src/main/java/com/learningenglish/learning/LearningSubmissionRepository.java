package com.learningenglish.learning;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LearningSubmissionRepository extends JpaRepository<LearningSubmission, UUID> {
    Optional<LearningSubmission> findByAccountIdAndRequestId(UUID accountId, UUID requestId);
    Optional<LearningSubmission> findByAttemptIdAndPosition(long attemptId, int position);
    List<LearningSubmission> findAllByAttemptIdOrderByPosition(long attemptId);
    List<LearningSubmission> findAllByAttemptIdIn(List<Long> attemptIds);
}
