package com.learningenglish.match;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;

public interface MatchRoomRepository extends JpaRepository<MatchRoom, UUID> {
    Optional<MatchRoom> findByHostIdAndRequestId(UUID owner, UUID request);
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select r from MatchRoom r where r.id = :id")
    Optional<MatchRoom> locked(UUID id);
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select r from MatchRoom r where r.code = :code")
    Optional<MatchRoom> lockedByCode(String code);
    List<MatchRoom> findByStatusAndEndsAtLessThanEqualOrderByEndsAtAsc(String status, Instant at, Pageable page);
}
