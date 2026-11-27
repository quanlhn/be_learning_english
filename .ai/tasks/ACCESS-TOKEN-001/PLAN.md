# ACCESS-TOKEN-001

2026-11-27. User explicitly requests auth-policy/API changes: register/login return access tokens, protected APIs use Bearer, no refresh token; update consolidated Swagger with meaningful descriptions for every operation. Preserve pre-existing uncommitted operator docs.

Use opaque 256-bit random tokens, SHA-256 hashes persisted via additive V8, configurable positive lifetime (default 1 hour), per-token logout revocation and account UUID principal. No dependency/signing-key upgrade. Browser APIs become stateless/header-only and no longer accept session cookie as authentication; CSRF is unnecessary for this header-only mechanism. Keep Telegram exact webhook secret chain independent. Keep deprecated csrf route as a harmless compatibility response if needed, document it clearly.

Implement security/filter/service/DTO, update security and HTTP integration tests, document token expiry/logout/migration and adjust runnable guides. Describe every actual API purpose/preconditions/use/response/errors in source-generated Swagger, preserve examples and explicit reference labels. Export through contract test; run standard/reference verify, inspect diff/security/compatibility and update task/module memory. No production DB/deploy/commit.
