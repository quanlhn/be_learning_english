# 0007 — HS256 JWT access tokens

Date: 2026-11-27. Requested by user; supersedes the opaque format in [0006](0006-opaque-access-tokens.md). Bearer transport, response metadata and per-token revocation remain unchanged.

- A constrained application JWT profile uses JDK HmacSHA256 and existing Jackson. No dependency/framework/version changes. Fixed HS256/JWT header; canonical Base64URL, exactly eight claims, strict duplicate/trailing-JSON checks, constant-time MAC comparison. This is not a general JOSE processor or external identity-provider integration.
- Claims: iss=be-learning-english, aud=be-learning-english-api, sub=account UUID, email, roles=[LEARNER], iat/exp=integer UTC seconds and random UUID jti. No passwords, hashes, chat identifiers or learning answers. Client may display the payload; authorization remains server-side.
- JWT_SECRET is required Base64 of at least 32 random bytes, external to source. No runtime default. Missing/invalid/short key prevents startup. Test-only fixture remains test scope. Keep the key stable across restarts; key replacement invalidates existing JWTs.
- [JwtAccessTokenCodec](../../src/main/java/com/learningenglish/account/security/JwtAccessTokenCodec.java) verifies signature/type/algorithm/issuer/audience/claim types/time/subject. [AccessTokenService](../../src/main/java/com/learningenglish/account/security/AccessTokenService.java) additionally checks persisted hash, expiry/revocation and matching owner. Existing V8 supports JWTs without modification or new migration.
- Retaining the hash registry intentionally preserves immediate per-token logout and DB-backed revocation. JWT does not imply DB-free authentication here. Opaque tokens from the previous implementation require re-login. No refresh token or automatic key rotation.
- User data is a snapshot at issue time; GET accounts/me supplies current profile/preferences. The payload is readable, not encrypted. Enforce HTTPS in deployed clients.

Specifications: [RFC 7519](https://www.rfc-editor.org/rfc/rfc7519), [RFC 8725](https://www.rfc-editor.org/rfc/rfc8725). Verification: [task result](../tasks/JWT-ACCESS-001/RESULT.md).
