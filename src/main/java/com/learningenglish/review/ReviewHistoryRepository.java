package com.learningenglish.review;

import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReviewHistoryRepository extends JpaRepository<ReviewHistory, UUID> {
    boolean existsByAccountIdAndSourceAndSourceEventId(UUID owner, ReviewSource source, UUID event);
    Page<ReviewHistory> findByAccountIdAndReviewItemIdOrderByOccurredAtAscIdAsc(UUID owner, UUID item, Pageable page);
}
