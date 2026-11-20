package com.learningenglish.review;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.time.Instant;
import com.learningenglish.account.EnglishLevel;
import com.learningenglish.account.StudyArea;

public interface ReviewItemRepository extends JpaRepository<ReviewItem, UUID> {
    Optional<ReviewItem> findByAccountIdAndKnowledgeKey(UUID accountId, String knowledgeKey);
    Page<ReviewItem> findByAccountIdOrderByDueAtAscIdAsc(UUID accountId, Pageable page);
    Optional<ReviewItem> findByIdAndAccountId(UUID id, UUID accountId);
    long countByAccountId(UUID accountId);
    long countByAccountIdAndDueAtLessThanEqual(UUID accountId, Instant at);
    @Query("select min(r.dueAt) from ReviewItem r where r.accountId = :owner and r.dueAt > :at")
    Instant nextDue(UUID owner, Instant at);
    @Query("select r from ReviewItem r where r.accountId = :owner and r.dueAt <= :at "
            + "and (:area is null or r.area = :area) and (:level is null or r.level = :level) order by r.dueAt, r.id")
    java.util.List<ReviewItem> due(UUID owner, Instant at, StudyArea area, EnglishLevel level, Pageable page);
}
