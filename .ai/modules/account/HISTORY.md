# Account history

## 2026-11-27 | JWT-ACCESS-001
- Added JwtAccessTokenCodec and HS256 user claims; service verifies JWT before hash-registry/owner/revocation checks. Required external signing key; existing response and Bearer transport retained. No refresh token/new migration/dependency.
- Standard 145 / reference 153 tests passed; zero failure/error/skip. PostgreSQL real-server and production deployment not run. [RESULT](../../tasks/JWT-ACCESS-001/RESULT.md). No commit.

## 2026-11-27 | ACCESS-TOKEN-001
- Replaced session authentication with persisted opaque Bearer tokens: registration/login metadata, hash-only storage, configurable expiry, per-token logout and additive V8. No refresh token; clients must log in again after expiry. Account tests cover token boundaries and rejection of legacy sessions; profile/owner-lock behavior retained.
- Full standard 136 / reference 144 tests passed (zero failure/error/skip); real PostgreSQL and production migration not run. [RESULT](../../tasks/ACCESS-TOKEN-001/RESULT.md). No commit.

## 2026-11-20 | TELEGRAM-001
- OpenAPI customizer excludes webhook CSRF and runs before full examples; account runtime/session policy unchanged. Migration test expects V7.
- All regressions retained in 132 standard / 140 reference tests. [RESULT](../../tasks/TELEGRAM-001/RESULT.md).

## 2026-11-19 | REVIEW-MATCH-001
- AccountFlowIT migration version expectation updated from 3 to 6. Account implementation/session policy unchanged by this task; existing owner-lock contract reused by review and matches.
- All account regressions passed within full 104 standard / 112 reference tests. [RESULT](../../tasks/REVIEW-MATCH-001/RESULT.md).

## 2026-11-19 | LEARNING-001
- Added narrow profile/owner-lock service contract for transactional learning writes; no cross-module repository access or auth policy changes.
- Regression coverage retains account tests; current migration assertion advances to V3. [RESULT](../../tasks/LEARNING-001/RESULT.md).

## 2026-11-19 | ACCOUNT-001
- Implemented SRS v1.1 flow 01 accounts/authentication, session/CSRF, own profile and default/per-area levels.
- Added main V2 migration and Boot-managed security dependencies without version upgrades; reference V1 unchanged.
- Added unit/integration coverage for SRS AC-01.01/02, negative validation/login, identity isolation, hashing, CSRF/session rotation/logout, Unicode passwords, uniqueness and optimistic stale writes.
- Scope, exact commands/results, live checks and infrastructure limits: [RESULT](../../tasks/ACCOUNT-001/RESULT.md); contract/client flow: [API](../../tasks/ACCOUNT-001/API.md).
- PostgreSQL localhost:5432 unavailable and no credentials supplied. No production migration, Git repo/commit, Angular UI or flow 05 implementation.
