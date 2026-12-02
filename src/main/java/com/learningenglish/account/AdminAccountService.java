package com.learningenglish.account;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AdminAccountService {
    private final AccountService accounts;
    private final JdbcTemplate jdbc;
    private final String bootstrapSecret;
    public AdminAccountService(AccountService accounts,JdbcTemplate jdbc,@Value("${app.auth.admin-bootstrap-secret:}") String secret) {
        this.accounts=accounts;this.jdbc=jdbc;this.bootstrapSecret=secret;
        if(!secret.isBlank() && secret.length()<32) { throw new IllegalArgumentException("Admin bootstrap secret must contain at least 32 characters."); }
    }
    @Transactional public AccountResponse bootstrap(String supplied,RegistrationRequest request) {
        if(bootstrapSecret.isBlank() || supplied==null || !MessageDigest.isEqual(bootstrapSecret.getBytes(StandardCharsets.UTF_8),supplied.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Admin bootstrap is unavailable.");
        }
        jdbc.queryForObject("SELECT id FROM admin_bootstrap_guard WHERE id=1 FOR UPDATE",Integer.class);
        if(jdbc.queryForObject("SELECT COUNT(*) FROM account_role WHERE role='ADMIN'",Long.class)>0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,"The first administrator has already been created.");
        }
        return accounts.registerAdmin(request);
    }
    @Transactional public AccountResponse create(UUID actor,RegistrationRequest request) { return accounts.createAdmin(actor,request); }
}
