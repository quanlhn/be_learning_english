package com.learningenglish.account;
import java.net.URI;
import com.learningenglish.account.security.AccessTokenService;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/auth")
public class AuthenticationController {
    private final AccessTokenService tokens;
    public AuthenticationController(AccessTokenService tokens) { this.tokens=tokens; }
    /** Deprecated compatibility endpoint; no cookie or CSRF state is created. */
    @Deprecated @GetMapping("/csrf") public CsrfResponse csrf() { return new CsrfResponse("X-CSRF-TOKEN", "not-required"); }
    @PostMapping("/register")
    public ResponseEntity<AuthenticationResponse> register(@Valid @RequestBody RegistrationRequest body) {
        return ResponseEntity.created(URI.create("/api/accounts/me")).cacheControl(CacheControl.noStore()).body(tokens.register(body));
    }
    @PostMapping("/login") public ResponseEntity<AuthenticationResponse> login(@Valid @RequestBody LoginRequest body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(tokens.login(body));
    }
    @PostMapping("/logout") public ResponseEntity<Void> logout(@io.swagger.v3.oas.annotations.Parameter(hidden=true) @RequestHeader("Authorization") String header) {
        tokens.revoke(header.substring(7));return ResponseEntity.noContent().build();
    }
    public record CsrfResponse(String headerName,String token) { }
}
