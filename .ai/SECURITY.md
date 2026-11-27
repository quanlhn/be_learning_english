# Security — verified 2026-11-27, JWT-ACCESS-001

Register/login return HS256-signed JWT Bearer access tokens with sub=account UUID, email, roles=[LEARNER], iss/aud/iat/exp/jti. JWT_SECRET must be Base64 of at least 32 random bytes, supplied externally with no runtime default. Header/algorithm are fixed; signature, issuer/audience, claim types and expiry are verified before trusting identity. Only SHA-256 hash/owner/issuedAt/expiry/revocation stored in V8; token owner must match JWT subject. Default 1h, configurable 1s–7d; no refresh token. Payload is readable and must never include passwords, hashes or Telegram identity. Changing signing key invalidates existing JWTs; old opaque tokens require re-login. Password provider/hash/normalization unchanged. Issuance is transactional with register; responses no-store, token DTO toString redacted.

Private APIs require Authorization header and derive UUID principal/ROLE_LEARNER. Session cookies, query tokens, HTTP Basic and legacy sessions do not authenticate; CSRF disabled for header-only APIs. Credential endpoints ignore expired client Authorization and verify supplied credentials. Missing/bad/expired/revoked tokens -> safe 401 AUTHENTICATION_REQUIRED + WWW-Authenticate Bearer. Logout revokes only the presented token; other valid logins survive. Token expiry/revocation persist across restart.

Exact POST Telegram webhook retains its own constant-time secret, private sender/chat/generation and dedup checks; it does not accept a learner access token instead of webhook secret. Other Telegram APIs require Bearer.

Ownership, pinned question privacy, private match mistakes, host/member guards, transaction/lock orders and sensitive logging boundaries unchanged. Never log token/password/provider URI or put token in query/cookies/public docs. TLS for deployed Bearer traffic; no permissive CORS added. Base/prod runtime docs remain disabled.

[Chain](../src/main/java/com/learningenglish/account/security/SecurityConfiguration.java), [filter](../src/main/java/com/learningenglish/account/security/AccessTokenFilter.java), [service](../src/main/java/com/learningenglish/account/security/AccessTokenService.java), [tests](../src/test/java/com/learningenglish/account/AccountFlowIT.java), [guide](../docs/AUTHENTICATION.md), [RESULT](tasks/ACCESS-TOKEN-001/RESULT.md).

[JWT codec](../src/main/java/com/learningenglish/account/security/JwtAccessTokenCodec.java), [JWT regression tests](../src/test/java/com/learningenglish/account/JwtAccessTokenCodecTest.java), [ADR](decisions/0007-jwt-access-tokens.md).
