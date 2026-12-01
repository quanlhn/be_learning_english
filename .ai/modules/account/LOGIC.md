# Account logic — verified 2026-11-27

JWT-ACCESS-001: service issues signed HS256 JWTs rather than random opaque tokens. JwtAccessTokenCodec adds UUID/email/LEARNER and standard claims, verifies fixed header/signature/issuer/audience/integer times/claim types. Service still requires V8 registry hash validity and matching subject/owner. Required JWT_SECRET is external; changing it invalidates old tokens. Expiry metadata and JWT exp use whole UTC seconds; independent jti ensures unique concurrent logins. No new schema/dependency.

ACCESS-TOKEN-001 replaces session auth. AccessTokenService.register wraps account creation/hash/unique check and token issue in one transaction. login uses the existing AuthenticationManager/DaoAuthenticationProvider and derives owner UUID from authenticated username. Account preferences/navigation semantics remain unchanged.

Issue signed HS256 JWT with UUID/email/roles and unique jti; persist SHA-256 hash/account/issuedAt/expiresAt/revoked in V8. Return token with Bearer/expiresIn seconds/expiresAt UTC; response uses no-store and redacted toString. Lifetime ACCESS_TOKEN_TTL defaults 30d, accepts 1s–30d. Verify JWT then registry hash/owner/expiry/revocation for every header-bearing protected request. At expiresAt the token is invalid. Each login is independent; logout revokes only the current token.

Stateless security uses NullSecurityContextRepository; no session, HTTP Basic, cookie or query-token fallback. CSRF disabled because browser cookies no longer authenticate. Credential endpoints ignore stale Authorization headers and use submitted credentials. Filter sets UUID principal/ROLE_LEARNER, safe 401 plus WWW-Authenticate Bearer on invalid credentials. GET csrf is deprecated compatibility data only. Telegram webhook keeps its separate secret chain.

Owner lock and optimistic-version preference behavior remain as before: account lock serializes learning/review/match writes; full replacement maps overrides inside transaction, duplicate email/stale write produce safe conflicts. Passwords stay salted PBKDF2; no password in response. [Client guide](../../../docs/AUTHENTICATION.md), [RESULT](../../tasks/ACCESS-TOKEN-001/RESULT.md).
