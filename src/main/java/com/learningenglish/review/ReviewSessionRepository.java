package com.learningenglish.review;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReviewSessionRepository extends JpaRepository<ReviewSession, Long> {
    Optional<ReviewSession> findByIdAndAccountId(long id, UUID owner);
    Optional<ReviewSession> findByAccountIdAndRequestId(UUID owner, UUID request);
    Optional<ReviewSession> findFirstByAccountIdAndStatusOrderByIdDesc(UUID owner, String status);
}
