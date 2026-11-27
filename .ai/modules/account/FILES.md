# Account files — verified 2026-11-27

Source root src/main/java/com/learningenglish/account.

| Files | Responsibility |
|---|---|
| AuthenticationController/Response | JSON register/login token metadata + no-store, authenticated logout, deprecated csrf compatibility |
| security/JwtAccessTokenCodec | Fixed HS256 JWT issue/verify, external key validation, canonical encoding and strict claims |
| security/AccessToken, AccessTokenRepository, AccessTokenService | V8 hash/expiry/revocation persistence; atomic issuance and existing credential provider |
| security/AccessTokenFilter, SecurityConfiguration, SecurityProblemHandler | Stateless Bearer verification, UUID/LEARNER, safe 401/403; no session fallback |
| AccountController/Service/Repository/Mapper/DTOs | Own profile/preferences, password hash/normalization/uniqueness, owner lock and effective levels unchanged |
| AccountExceptionHandler, EmailAlreadyRegisteredException | Existing generic credential/duplicate/stale-write errors |
| src/main/resources/db/migration/V8__create_access_tokens.sql | Additive access token table/index; prior migrations unchanged |
| src/test/java/com/learningenglish/account | Existing validation/ownership/stale-write + token/no-session/expiry/revocation/independent login/security tests |

Legacy SessionAuthenticator and AccountOpenApiConfiguration removed; central documentation customizer now documents MVC logout, Bearer and per-operation use. [RESULT](../../tasks/ACCESS-TOKEN-001/RESULT.md).
