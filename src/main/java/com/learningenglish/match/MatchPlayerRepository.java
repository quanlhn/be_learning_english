package com.learningenglish.match;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MatchPlayerRepository extends JpaRepository<MatchPlayer, UUID> {
    Optional<MatchPlayer> findByRoomIdAndAccountId(UUID room, UUID owner);
    List<MatchPlayer> findByRoomIdOrderByIdAsc(UUID room);
}
