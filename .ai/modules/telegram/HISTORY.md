# Telegram history

## 2026-12-24 | TELEGRAM-SCHEDULE-003
- V17 (owner approved): several times a day, 1–10 questions, one reminder, quiet hours, check marks on buttons. [RESULT](../../tasks/TELEGRAM-SCHEDULE-003/RESULT.md).

## 2026-12-24 | TELEGRAM-UX-002
- Buttons, per-question answers, no forced Reply, commands, statistics, readable messages, partial lessons and skip notices. No migration or dependency.
- Split webhook handling and the outgoing queue out of TelegramService. Added QuestionBank.find, which returns empty instead of throwing.
- After independent review: partly sent lessons stay answerable, stray text is not graded, outages up to 12 h are survived, open reviews are repeated instead of duplicated, met knowledge continues with unused questions.
- After the second review: chat is refused without looking at the key, a reply may repeat its question number, scheduled reviews are filled up, a split question without its last part can be fetched again.
- Full standard 282 tests passed on H2; reference last ran before the second review (286). PostgreSQL and a live bot were not run. [RESULT](../../tasks/TELEGRAM-UX-002/RESULT.md). No commit.

## 2026-11-27 | ACCESS-TOKEN-001
- Account-facing APIs now use Bearer tokens in docs/native HTTP tests. Exact POST webhook retains its separate secret chain. Telegram provider mocked; no live bot request. Module guard/owner ordering unchanged.
- Full standard 136 / reference 144 tests passed (zero failure/error/skip); real PostgreSQL and production migration not run. [RESULT](../../tasks/ACCESS-TOKEN-001/RESULT.md). No commit.

## 2026-11-20 | TELEGRAM-001
- Implemented full SRS flow 05 with additive V7, optional secure webhook/provider and owner-only browser integration.
- Reused existing question grader and shared review schedule/history; added guide and standalone Swagger with route/example checks.
- Test commands/results and explicit PostgreSQL/live-provider limits: [RESULT](../../tasks/TELEGRAM-001/RESULT.md). No production migration/deployment/commit.
