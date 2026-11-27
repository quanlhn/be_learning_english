package com.learningenglish.account.security;

import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.*;

@Entity @Table(name="account_access_token")
public class AccessToken {
    @Id @Column(length=64) private String tokenHash;
    @Column(nullable=false) private UUID accountId;
    @Column(nullable=false) private Instant issuedAt;
    @Column(nullable=false) private Instant expiresAt;
    @Column(nullable=false) private boolean revoked;
    protected AccessToken() { }
    public AccessToken(String hash,UUID owner,Instant issued,Instant expiry) { tokenHash=hash;accountId=owner;issuedAt=issued;expiresAt=expiry; }
    public UUID getAccountId() { return accountId; }
    public boolean valid(Instant now) { return !revoked && now.isBefore(expiresAt); }
    public void revoke() { revoked=true; }
}
