# Environments — verified 2026-11-19

2026-11-27 JWT-ACCESS-001 supersedes opaque tokens: HS256 JWT carries account UUID/email/roles and standard lifetime/issuer/audience/jti claims. JWT_SECRET (Base64, at least 32 random bytes) required. V8 hash registry still enforces expiry/owner/revocation; no new migration or dependency. [Guide](../docs/AUTHENTICATION.md), [RESULT](tasks/JWT-ACCESS-001/RESULT.md). Earlier dated auth notes are historical.

2026-11-27 ACCESS-TOKEN-001: register/login return expiring opaque Bearer tokens; private APIs no longer use session/CSRF, no refresh token. Additive V8 stores token hashes/expiry/revocation, V1–V7 unchanged. [Guide](../docs/AUTHENTICATION.md), [RESULT](tasks/ACCESS-TOKEN-001/RESULT.md). Prior dated notes are historical.

2026-11-20 Telegram: `TELEGRAM_ENABLED=false` default; enabled deployment requires server-only TELEGRAM_BOT_TOKEN, TELEGRAM_BOT_USERNAME (without @), TELEGRAM_WEBHOOK_SECRET. Worker defaults enabled/inert when module disabled; `app.telegram.worker-enabled=false` disables processing outgoing/schedules for tests/intentional maintenance. Link TTL 10m (max 1h), tick 1000ms. No automatic webhook registration or credentials in examples. [Guide](../docs/TELEGRAM-SETUP.md).

Flows 03/04 require no new secrets or services. Optional `app.review.*` controls positive ordered scheduling delays; `app.matches.scheduling-enabled` defaults true and `app.matches.tick-delay` defaults 1000ms. [Exact properties/defaults](tasks/REVIEW-MATCH-001/API.md). Tests replace UTC Clock and disable the automatic sweep while explicitly testing completion.

| Profile | Database | Logging | API docs |
|---|---|---|---|
| base (no profile) | Required DB_* PostgreSQL | Console | Off |
| local | Required DB_* PostgreSQL | Console | On |
| dev | Required DB_* PostgreSQL | ECS JSON | On |
| test | TEST_DB_* or H2 in memory | Console | On |
| prod | Required DB_* PostgreSQL | ECS JSON | Off |

Sources: `src/main/resources/application*.yml`, `src/test/resources/application*.yml`. `test` and `postgres-test` are test resources and are not shipped in the normal JAR. Additional Spring profile `reference` selects demo migration locations; its resource and source files only exist with Maven `-Preference`. Do not combine development/test profiles with prod in deployments.

Session: 30-minute idle timeout, cookie-only, HttpOnly/SameSite=Lax; prod Secure requires HTTPS. In-memory sessions are lost on restart. No JWT signing key. [Angular/session-CSRF integration](tasks/ACCOUNT-001/API.md).

`SERVER_ADDRESS` defaults to 127.0.0.1, `SERVER_PORT` to 8080. Required environment variables have no secret fallback. `.env.example` is a template for shell exports; no dotenv loader is installed. Database/server provisioning and deployment are not part of initialization. [Vietnamese commands](../README-CODEX-SETUP.md).
