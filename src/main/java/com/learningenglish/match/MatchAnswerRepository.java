package com.learningenglish.match;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MatchAnswerRepository extends JpaRepository<MatchAnswer, UUID> {
    Optional<MatchAnswer> findByRoomIdAndAccountIdAndRequestId(UUID room, UUID owner, UUID request);
    Optional<MatchAnswer> findByRoomIdAndAccountIdAndPosition(UUID room, UUID owner, int position);
    long countByRoomIdAndPosition(UUID room, int position);
    List<MatchAnswer> findByRoomIdOrderByPositionAsc(UUID room);
}
