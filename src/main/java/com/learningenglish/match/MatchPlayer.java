package com.learningenglish.match;

import java.util.UUID;
import jakarta.persistence.*;

@Entity
@Table(name = "match_player")
public class MatchPlayer {
    @Id private UUID id;
    @Column(name = "room_id", nullable = false) private UUID roomId;
    @Column(name = "account_id", nullable = false) private UUID accountId;
    @Column(name = "display_name", nullable = false, length = 60) private String displayName;
    @Column(nullable = false) private boolean ready;
    protected MatchPlayer() { }
    public MatchPlayer(UUID room, UUID owner, String name) { id = UUID.randomUUID(); roomId = room; accountId = owner; displayName = name; }
    public UUID getId() { return id; }
    public UUID getAccountId() { return accountId; }
    public String getDisplayName() { return displayName; }
    public boolean isReady() { return ready; }
    public void setReady(boolean value) { ready = value; }
}
