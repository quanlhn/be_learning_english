# Telegram scheduled learning and review

2026-12-24 UI-REDESIGN-005 (working tree, no migration): WORD_ASSEMBLY shows its letters in one line and asks for the whole word; numbers and old codes are still graded. `TelegramChatter.hint` lets a word through when it uses exactly the given letters. [RESULT](../../tasks/UI-REDESIGN-005/RESULT.md).

2026-12-24 VOCABULARY-DICTIONARY-004: `/dict <word>` lists up to 20 buttons (`w:<short id>`), a tap sends the entry. No migration of telegram tables. [RESULT](../../tasks/VOCABULARY-DICTIONARY-004/RESULT.md).

2026-12-24 TELEGRAM-SCHEDULE-003 (working tree, migration V17): several times a day, 1–10 questions, one reminder for unanswered scheduled lessons, quiet hours, check mark on the chosen button. [LOGIC](LOGIC.md), [RESULT](../../tasks/TELEGRAM-SCHEDULE-003/RESULT.md).

2026-12-24 TELEGRAM-UX-002 (working tree, no migration): one message per question with inline A/B/C/D buttons, answers kept per question and graded once when complete, plain messages without Reply, commands /hoc /on /de /thongke /lich /tamdung /tieptuc /help, readable HTML messages in the schedule's zone, partial lessons instead of silence, one notice per skip reason, GET /api/telegram/statistics. The webhook must be registered again with allowed_updates message + callback_query. Current behaviour: [LOGIC](LOGIC.md). Schema proposal, since applied as V17: [proposal](../../../docs/TELEGRAM-SCHEMA-PROPOSAL.md). [PLAN](../../tasks/TELEGRAM-UX-002/PLAN.md), [RESULT](../../tasks/TELEGRAM-UX-002/RESULT.md). Older notes below that require Reply or a complete answer set are superseded.

2026-12-03 documentation: TELEGRAM-SETUP.md rewritten for Ubuntu systemd (`learning-english`, `learning-english-tunnel`), app.env and existing Cloudflare routes. Webhook uses api.quanlhn.com/api/telegram/webhook; safe administrative helper reads Telegram config privately. Documents V13 learner-visible requirement, private bytea audio exclusion and 1/3/4/5 bot question counts. Syntax/links checked; no live bot calls, VM changes or backend code changes. [Result](../../tasks/TELEGRAM-UBUNTU-DOCS/RESULT.md).

Verified 2026-11-27 ACCESS-TOKEN-001: private APIs now use Bearer access tokens; cookie/CSRF login replaced, no refresh token. Webhook Telegram keeps its server secret. Existing ownership/domain rules unchanged. [Current client guide](../../../docs/AUTHENTICATION.md), [RESULT](../../tasks/ACCESS-TOKEN-001/RESULT.md). Older notes below describe previous auth contracts.

Contract source: [TelegramDtos](../../../src/main/java/com/learningenglish/telegram/TelegramDtos.java) explicitly names Telegram* schemas; Update fields use Telegram snake_case, browser DTOs expose no chat IDs/credentials.

Verified 2026-11-20, TELEGRAM-001. SRS flow 05: owner settings, hashed one-time link, private identity binding, weekly IANA schedule/pause/disconnect, pinned delivery history, durable sends, reply parsing/grading, late reply and webhook dedup. Default disabled; no new dependency. Source `src/main/java/com/learningenglish/telegram`, [V7](../../../src/main/resources/db/migration/V7__create_telegram_integration.sql).

Browser routes retain LEARNER session/CSRF; exact POST webhook uses a separate constant-time secret chain. No public owner/chat/token in history DTOs. Services use public AccountService/QuestionBank/ReviewInboxService boundaries. Lock order Telegram guard -> owner, never across HTTP. Worker claim/send/ack preserves durable state and avoids blind ambiguous resends.

Tests TelegramTimesTest/TelegramFormatTest/TelegramHttpGatewayTest/TelegramFlowIT/TelegramHttpIT, real QuestionBank selection and OpenApiContractIT. [API](../../tasks/TELEGRAM-001/API.md), [guide](../../../docs/TELEGRAM-SETUP.md), [RESULT](../../tasks/TELEGRAM-001/RESULT.md), [FILES](FILES.md), [LOGIC](LOGIC.md), [HISTORY](HISTORY.md). PostgreSQL/live bot require environment verification; no production migration/deployment.
