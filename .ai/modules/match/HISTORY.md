# Match history

## 2026-11-20 | TELEGRAM-001
- Match runtime unchanged. Explicit DTO schema names prevent OpenAPI collisions; common/private response examples added centrally. Full regression suite passed. [RESULT](../../tasks/TELEGRAM-001/RESULT.md).

## 2026-11-19 | REVIEW-MATCH-001
- Added SRS flow 04 state machine, common server-timed questions, idempotent receipts, leaderboard/own mistakes and scheduled completion.
- V6 schema; no dependency/framework/auth-policy upgrade. Concurrent joins/answers/room finalization and rollback, exact deadline transition, privacy and two-client native HTTP covered.
- [Exact commands/results](../../tasks/REVIEW-MATCH-001/RESULT.md). No production migration/deployment/commit; pre-existing uncommitted flow 02 work preserved.
