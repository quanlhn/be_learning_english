# Telegram history

## 2026-11-27 | ACCESS-TOKEN-001
- Account-facing APIs now use Bearer tokens in docs/native HTTP tests. Exact POST webhook retains its separate secret chain. Telegram provider mocked; no live bot request. Module guard/owner ordering unchanged.
- Full standard 136 / reference 144 tests passed (zero failure/error/skip); real PostgreSQL and production migration not run. [RESULT](../../tasks/ACCESS-TOKEN-001/RESULT.md). No commit.

## 2026-11-20 | TELEGRAM-001
- Implemented full SRS flow 05 with additive V7, optional secure webhook/provider and owner-only browser integration.
- Reused existing question grader and shared review schedule/history; added guide and standalone Swagger with route/example checks.
- Test commands/results and explicit PostgreSQL/live-provider limits: [RESULT](../../tasks/TELEGRAM-001/RESULT.md). No production migration/deployment/commit.
