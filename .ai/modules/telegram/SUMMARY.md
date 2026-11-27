# Telegram scheduled learning and review

Contract source: [TelegramDtos](../../../src/main/java/com/learningenglish/telegram/TelegramDtos.java) explicitly names Telegram* schemas; Update fields use Telegram snake_case, browser DTOs expose no chat IDs/credentials.

Verified 2026-11-20, TELEGRAM-001. SRS flow 05: owner settings, hashed one-time link, private identity binding, weekly IANA schedule/pause/disconnect, pinned delivery history, durable sends, reply parsing/grading, late reply and webhook dedup. Default disabled; no new dependency. Source `src/main/java/com/learningenglish/telegram`, [V7](../../../src/main/resources/db/migration/V7__create_telegram_integration.sql).

Browser routes retain LEARNER session/CSRF; exact POST webhook uses a separate constant-time secret chain. No public owner/chat/token in history DTOs. Services use public AccountService/QuestionBank/ReviewInboxService boundaries. Lock order Telegram guard -> owner, never across HTTP. Worker claim/send/ack preserves durable state and avoids blind ambiguous resends.

Tests TelegramTimesTest/TelegramFormatTest/TelegramHttpGatewayTest/TelegramFlowIT/TelegramHttpIT, real QuestionBank selection and OpenApiContractIT. [API](../../tasks/TELEGRAM-001/API.md), [guide](../../../docs/TELEGRAM-SETUP.md), [RESULT](../../tasks/TELEGRAM-001/RESULT.md), [FILES](FILES.md), [LOGIC](LOGIC.md), [HISTORY](HISTORY.md). PostgreSQL/live bot require environment verification; no production migration/deployment.
