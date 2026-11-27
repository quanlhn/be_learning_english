# Review inbox history

## 2026-11-27 | ACCESS-TOKEN-001
- Review/session/inbox controller documentation now requires Bearer tokens; real HTTP tests use issued tokens. Backfill migration regression validates through V8. Immutable results, schedules and lock order unchanged.
- Full standard 136 / reference 144 tests passed (zero failure/error/skip); real PostgreSQL and production migration not run. [RESULT](../../tasks/ACCESS-TOKEN-001/RESULT.md). No commit.

## 2026-11-20 | TELEGRAM-001
- Trusted dueItems/recordTelegramResult contracts reuse owner lock/history dedup/shared intervals. Correct new work without a review item stays in Telegram history; wrong items merge by owner/knowledge.
- No review HTTP break; explicit schema names. Full 132 standard / 140 reference passed, including grade/history/update rollback and cross-source scheduling. [RESULT](../../tasks/TELEGRAM-001/RESULT.md).

## 2026-11-19 | REVIEW-MATCH-001
- Completed flow 03 due selection, source history, variant/hint review sessions, configurable rescheduling, resume/idempotency and summaries. Existing web inbox integration retained.
- V4 additive schema and V5 portable Java backfill; new quick-match/trusted Telegram source contracts share the same knowledge schedule. Actual Telegram bot remains flow 05.
- Concurrency/source replay/upgrade/native HTTP and full legacy regression: [RESULT](../../tasks/REVIEW-MATCH-001/RESULT.md). No production action/commit; pre-existing flow 02 work preserved.

## 2026-11-19 | LEARNING-001
- Added minimum flow 02 integration: unique own knowledge-item inbox, due-now mistake aggregation, original source references and own paginated list.
- Validated rollback, parallel upsert, retry dedup, privacy and exclusion of self-recording/correct/invalid answers.
- Full review grading/rescheduling and Telegram/room sources remain separate scope. [RESULT](../../tasks/LEARNING-001/RESULT.md); no Git commit or production migration.
