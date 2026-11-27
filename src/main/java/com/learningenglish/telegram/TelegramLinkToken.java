package com.learningenglish.telegram;

import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.*;

@Entity @Table(name="telegram_link_token")
public class TelegramLinkToken {
    @Id @Column(length=64) private String tokenHash;
    @Column(nullable=false) private UUID accountId;
    @Column(nullable=false) private Instant expiresAt;
    @Column(nullable=false) private boolean consumed;
    protected TelegramLinkToken() { }
    public TelegramLinkToken(String hash, UUID owner, Instant expiry) { tokenHash=hash; accountId=owner; expiresAt=expiry; }
    public UUID getAccountId() { return accountId; }
    public Instant getExpiresAt() { return expiresAt; }
    public boolean isConsumed() { return consumed; }
    public void consume() { consumed=true; }
}
