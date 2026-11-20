package com.learningenglish.review;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReviewResponseRepository extends JpaRepository<ReviewResponse, UUID> {
    Optional<ReviewResponse> findByAccountIdAndRequestId(UUID owner, UUID request);
    List<ReviewResponse> findBySessionIdOrderByPositionAsc(long session);
}
