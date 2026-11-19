# ACCOUNT-001 — SRS flow 01: accounts and learning levels

Date: 2026-11-19. Source: `SRS-Website-Hoc-Tieng-Anh.docx` v1.1, paragraphs 31–49 (FR-01.01–04, ALT-01.01–02, AC-01.01–02), SYS-01/02. Local extracted evidence: `.ai/generated/srs-extracted.txt`.

## Scope and authorization
The user explicitly requested implementation of account authentication and stored levels. This authorizes the necessary initial account schema, Spring Security dependency/security policy and tests within this module. No runtime/framework upgrade, production migration, deployment, frontend, Telegram integration or unrelated flow implementation.

## Acceptance and decisions
- Register normalized email (strip + Locale.ROOT lowercase, no provider-specific rewriting) uniquely; hash passwords; auto sign in. Login uses generic invalid-credential errors. Signout invalidates session.
- First authentication without a default level returns SELECT_LEVEL. With a configured level, login returns TODAY or a requested symbolic permitted destination, supporting return after session expiry without accepting arbitrary redirect URLs.
- Choose default B1/B2/C1/C2; optionally override each of VOCABULARY, GRAMMAR, PRONUNCIATION, READING, LISTENING. Missing overrides inherit default. Clearing/replacing overrides must work. Only the authenticated account is read/updated; no client-supplied account ID.
- Choosing a level completes backend prerequisites. Telegram may be configured or skipped by client navigation without a mandatory Telegram state; integration belongs to flow 05. Do not invent lesson counts or build Today UI.
- Minimal defaults not specified by SRS: password 8–128 characters without trimming; Spring Security PBKDF2 salted password encoding (versioned ID), browser HttpOnly/SameSite=Lax session cookie, 30-minute idle timeout, Secure cookie in prod. Same-origin Angular via dev proxy; no permissive CORS, JWT, refresh token, email verification or reset flow.
- Retain CSRF on all unsafe requests, including register/login/logout. Public GET /api/auth/csrf supplies header/token; refresh it after authentication/logout. Login explicitly rotates session, clears CSRF token and saves security context as required by Spring Security 6.
- Add managed starter-security and security-test only. Use existing DTO records, service transactions, mapper, ProblemDetail, JPA/Flyway, JUnit 5/Mockito and Failsafe.
- Main migration is V2, leaving existing isolated demo V1 immutable and avoiding version conflict when profiles combine. Account UUID ID, normalized email unique, hash only, nullable default level, enum map of overrides, optimistic version for concurrent edits.
- Public allowlist: auth registration/login/CSRF/logout, health, docs resources (still disabled in prod). Protect other routes. Existing reference tests run with authenticated learner and valid CSRF; production isolation must still prove absence of reference/docs under authenticated access.

## Implementation and checks
1. Save a targeted pre-change baseline; implement account model/repository/service/DTO/API, security configuration and safe error contracts; configure session and logging privacy.
2. Add unit and integration tests for both SRS acceptance examples, normalization/duplicate including database uniqueness, bad input/login, session persistence/rotation/logout, actual CSRF handshake, cross-account isolation, fallback/reset, production cookie/security and OpenAPI.
3. Run standard and reference `clean verify`, inspect reports/artifact and live HTTP session flow if feasible. Test real PostgreSQL only with dedicated test environment, never production.
4. Review baseline diff/new source, update affected module/platform memory and API/DB/security/setup documentation, record exact results/limits.

Workspace has no Git; use saved baseline + explicit changed-file review. PostgreSQL environment previously unavailable: recheck, record any remaining verification limitation honestly.
