package com.learningenglish.learning;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface LearningAttemptRepository extends JpaRepository<LearningAttempt, Long> {
    Optional<LearningAttempt> findByIdAndAccountId(long id, UUID accountId);
    Optional<LearningAttempt> findByAccountIdAndStartRequestId(UUID accountId, UUID startRequestId);
    Optional<LearningAttempt> findFirstByAccountIdAndLessonIdOrderByIdDesc(UUID accountId, UUID lessonId);
    Optional<LearningAttempt> findFirstByAccountIdAndStatusOrderByIdDesc(UUID accountId, AttemptStatus status);

    org.springframework.data.domain.Page<LearningAttempt> findByAccountIdOrderByIdDesc(UUID accountId,
            org.springframework.data.domain.Pageable page);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from LearningAttempt a where a.id = :id and a.accountId = :owner")
    Optional<LearningAttempt> findOwnedForUpdate(long id, UUID owner);

    /** Newest attempt of every lesson the learner has opened, newest first. */
    @Query("select a from LearningAttempt a where a.accountId = :owner "
            + "and a.id = (select max(b.id) from LearningAttempt b where b.accountId = :owner and b.lessonId = a.lessonId) "
            + "order by a.id desc")
    List<LearningAttempt> latestPerLesson(UUID owner);

    @Query("select a from LearningAttempt a where a.accountId = :owner and a.lessonId in :lessons "
            + "and a.id = (select max(b.id) from LearningAttempt b where b.accountId = :owner and b.lessonId = a.lessonId)")
    List<LearningAttempt> latestForLessons(UUID owner, List<UUID> lessons);
}
