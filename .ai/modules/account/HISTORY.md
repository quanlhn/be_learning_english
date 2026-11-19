# Account history

## 2026-11-19 | ACCOUNT-001
- Implemented SRS v1.1 flow 01 accounts/authentication, session/CSRF, own profile and default/per-area levels.
- Added main V2 migration and Boot-managed security dependencies without version upgrades; reference V1 unchanged.
- Added unit/integration coverage for SRS AC-01.01/02, negative validation/login, identity isolation, hashing, CSRF/session rotation/logout, Unicode passwords, uniqueness and optimistic stale writes.
- Scope, exact commands/results, live checks and infrastructure limits: [RESULT](../../tasks/ACCOUNT-001/RESULT.md); contract/client flow: [API](../../tasks/ACCOUNT-001/API.md).
- PostgreSQL localhost:5432 unavailable and no credentials supplied. No production migration, Git repo/commit, Angular UI or flow 05 implementation.
