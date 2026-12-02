package com.learningenglish.account.security;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;
import com.learningenglish.account.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service @Transactional(readOnly=true)
public class AccessTokenService {
    private final AccessTokenRepository tokens;
    private final AccountService accounts;
    private final AuthenticationManager manager;
    private final Clock clock;
    private final Duration ttl;
    private final JwtAccessTokenCodec jwt;
    public AccessTokenService(AccessTokenRepository tokens,AccountService accounts,AuthenticationManager manager,Clock clock,
            @Value("${app.auth.access-token-ttl:30d}") Duration ttl,JwtAccessTokenCodec jwt) {
        if(ttl.compareTo(Duration.ofSeconds(1))<0||ttl.compareTo(Duration.ofDays(30))>0) { throw new IllegalArgumentException("Access token TTL must be between one second and 30 days."); }
        this.tokens=tokens;this.accounts=accounts;this.manager=manager;this.clock=clock;this.ttl=ttl;this.jwt=jwt;
    }
    @Transactional public AuthenticationResponse register(RegistrationRequest request) {
        return issue(accounts.register(request),NavigationTarget.SELECT_LEVEL);
    }
    @Transactional public AuthenticationResponse login(LoginRequest request) {
        var authentication=manager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(request.email(),request.password()));
        var account=accounts.getProfile(UUID.fromString(authentication.getName()));
        return issue(account,account.levelConfigured()?(request.returnTo()==null?NavigationTarget.TODAY:request.returnTo()):NavigationTarget.SELECT_LEVEL);
    }
    private AuthenticationResponse issue(AccountResponse account,NavigationTarget next) {
        Instant issued=clock.instant().truncatedTo(java.time.temporal.ChronoUnit.SECONDS),expires=issued.plusSeconds(ttl.toSeconds());
        String raw=jwt.issue(account,issued,expires);
        tokens.saveAndFlush(new AccessToken(hash(raw),account.id(),issued,expires));
        return new AuthenticationResponse(account,next,raw,"Bearer",ttl.toSeconds(),expires);
    }
    public Optional<UUID> authenticate(String raw) {
        return jwt.verify(raw).flatMap(owner->tokens.findById(hash(raw))
                .filter(t->t.valid(clock.instant())&&owner.equals(t.getAccountId())).map(AccessToken::getAccountId));
    }
    public java.util.List<org.springframework.security.core.GrantedAuthority> authorities(UUID owner) {
        return accounts.currentRoles(owner).stream().<org.springframework.security.core.GrantedAuthority>map(role->
                new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_"+role.name())).toList();
    }
    @Transactional public void revoke(String raw) { if(raw!=null) { tokens.findById(hash(raw)).ifPresent(AccessToken::revoke); } }
    public static String hash(String raw) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8))); }
        catch(NoSuchAlgorithmException impossible) { throw new IllegalStateException("Token digest unavailable."); }
    }
}
