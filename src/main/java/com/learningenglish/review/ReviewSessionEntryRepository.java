package com.learningenglish.review;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReviewSessionEntryRepository extends JpaRepository<ReviewSessionEntry, UUID> {
    Optional<ReviewSessionEntry> findBySessionIdAndPosition(long sessionId, int position);
}
