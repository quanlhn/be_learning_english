package com.learningenglish.account;

import java.net.URI;
import java.util.UUID;

import com.learningenglish.account.security.SessionAuthenticator;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthenticationController {

    private final AccountService service;
    private final SessionAuthenticator sessionAuthenticator;

    public AuthenticationController(AccountService service, SessionAuthenticator sessionAuthenticator) {
        this.service = service;
        this.sessionAuthenticator = sessionAuthenticator;
    }

    @GetMapping("/csrf")
    public CsrfResponse csrf(@Parameter(hidden = true) CsrfToken token) {
        return new CsrfResponse(token.getHeaderName(), token.getToken());
    }

    @PostMapping("/register")
    public ResponseEntity<AuthenticationResponse> register(@Valid @RequestBody RegistrationRequest body,
            HttpServletRequest request, HttpServletResponse response) {
        AccountResponse account = service.register(body);
        sessionAuthenticator.signIn(body.email(), body.password(), request, response);
        return ResponseEntity.created(URI.create("/api/accounts/me"))
                .body(new AuthenticationResponse(account, NavigationTarget.SELECT_LEVEL));
    }

    @PostMapping("/login")
    public AuthenticationResponse login(@Valid @RequestBody LoginRequest body,
            HttpServletRequest request, HttpServletResponse response) {
        UUID id = sessionAuthenticator.signIn(body.email(), body.password(), request, response);
        AccountResponse account = service.getProfile(id);
        NavigationTarget next = account.levelConfigured()
                ? (body.returnTo() == null ? NavigationTarget.TODAY : body.returnTo())
                : NavigationTarget.SELECT_LEVEL;
        return new AuthenticationResponse(account, next);
    }

    public record CsrfResponse(String headerName, String token) {
    }
}
