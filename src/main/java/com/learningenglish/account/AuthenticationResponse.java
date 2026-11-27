package com.learningenglish.account;

public record AuthenticationResponse(AccountResponse account, NavigationTarget nextStep,
        @io.swagger.v3.oas.annotations.media.Schema(description="HS256-signed JWT containing sub (account UUID), email, roles, iss, aud, iat, exp and jti. User information is a snapshot at issuance. Send as Authorization: Bearer <accessToken>.", format="jwt") String accessToken,
        String tokenType, long expiresIn, java.time.Instant expiresAt) {
    @Override public String toString() { return "AuthenticationResponse[nextStep="+nextStep+", accessToken=REDACTED]"; }
}
