# JWT-ACCESS-001

User requests JWT access tokens containing user information; no refresh token. This authorizes the change to the authentication contract. Preserve all earlier uncommitted work.

- Implement a constrained HS256 JWT codec using existing Jackson/JDK HMAC (no new dependency). Require externally configured Base64 secret of at least 32 random bytes; tests use a labelled test-only key. Fixed algorithm/type, issuer/audience, subject UUID, email, LEARNER role, issued/expiry seconds and random jti. Reject tampering, wrong key/algorithm/issuer/audience, missing or invalid claims and expiry.
- Retain the existing V8 token-hash registry for per-token logout/revocation and account ownership; no schema change. JWT claims are a snapshot at issuance. No passwords, password hashes, Telegram identifiers or answer data in payload.
- Update service/filter documentation, JWT tests, HTTP account regression and source-generated Swagger; preserve Bearer header/response fields and separate Telegram webhook secret.
- Verify focused tests, full standard/reference builds, OpenAPI export, local links and diff. Update account/platform memory and result. No production DB/cloud changes, no dependency/version change.

Primary specifications: [RFC 7519](https://www.rfc-editor.org/rfc/rfc7519), [RFC 8725](https://www.rfc-editor.org/rfc/rfc8725). No generic JOSE feature support: only the documented application access-token profile.
