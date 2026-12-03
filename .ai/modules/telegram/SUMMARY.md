# Telegram scheduled learning and review

2026-12-03 documentation: TELEGRAM-SETUP.md rewritten for Ubuntu systemd (`learning-english`, `learning-english-tunnel`), app.env and existing Cloudflare routes. Webhook uses api.quanlhn.com/api/telegram/webhook; safe administrative helper reads Telegram config privately. Documents V13 learner-visible requirement, private bytea audio exclusion and 1/3/4/5 bot question counts. Syntax/links checked; no live bot calls, VM changes or backend code changes. [Result](../../tasks/TELEGRAM-UBUNTU-DOCS/RESULT.md).

Verified 2026-11-27 ACCESS-TOKEN-001: private APIs now use Bearer access tokens; cookie/CSRF login replaced, no refresh token. Webhook Telegram keeps its server secret. Existing ownership/domain rules unchanged. [Current client guide](../../../docs/AUTHENTICATION.md), [RESULT](../../tasks/ACCESS-TOKEN-001/RESULT.md). Older notes below describe previous auth contracts.

Contract source: [TelegramDtos](../../../src/main/java/com/learningenglish/telegram/TelegramDtos.java) explicitly names Telegram* schemas; Update fields use Telegram snake_case, browser DTOs expose no chat IDs/credentials.

Verified 2026-11-20, TELEGRAM-001. SRS flow 05: owner settings, hashed one-time link, private identity binding, weekly IANA schedule/pause/disconnect, pinned delivery history, durable sends, reply parsing/grading, late reply and webhook dedup. Default disabled; no new dependency. Source `src/main/java/com/learningenglish/telegram`, [V7](../../../src/main/resources/db/migration/V7__create_telegram_integration.sql).

Browser routes retain LEARNER session/CSRF; exact POST webhook uses a separate constant-time secret chain. No public owner/chat/token in history DTOs. Services use public AccountService/QuestionBank/ReviewInboxService boundaries. Lock order Telegram guard -> owner, never across HTTP. Worker claim/send/ack preserves durable state and avoids blind ambiguous resends.

Tests TelegramTimesTest/TelegramFormatTest/TelegramHttpGatewayTest/TelegramFlowIT/TelegramHttpIT, real QuestionBank selection and OpenApiContractIT. [API](../../tasks/TELEGRAM-001/API.md), [guide](../../../docs/TELEGRAM-SETUP.md), [RESULT](../../tasks/TELEGRAM-001/RESULT.md), [FILES](FILES.md), [LOGIC](LOGIC.md), [HISTORY](HISTORY.md). PostgreSQL/live bot require environment verification; no production migration/deployment.
