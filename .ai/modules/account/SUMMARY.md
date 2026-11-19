# Account and learning preferences

Verified 2026-11-19, ACCOUNT-001. Implements SRS flow 01: normalized unique email registration/login, hashed passwords, session lifecycle, own profile, default B1/B2/C1/C2 plus per-area overrides and inherited effective levels. New accounts authenticate into SELECT_LEVEL; configured login defaults to TODAY or a symbolic return destination. Telegram setup is optional client navigation; no bot/lesson/UI implementation here.

Source: `src/main/java/com/learningenglish/account` (DTO/controller/service/entity/repository/mapper/advice), `account/security` (security chain, session persistence and filter errors), main [V2 migration](../../../src/main/resources/db/migration/V2__create_accounts_and_learning_preferences.sql). Dependencies: managed Spring Security, MVC/Validation, JPA/Flyway, shared safe validation advice; no feature dependencies.

Boundary: private routes require session role LEARNER, UUID derived from principal; never accept owner ID. Session-CSRF required on mutations. Tests: `src/test/java/com/learningenglish/account/AccountServiceTest.java`, `AccountFlowIT.java`. [API and client handshake](../../tasks/ACCOUNT-001/API.md), [FILES](FILES.md), [LOGIC](LOGIC.md), [history](HISTORY.md), [verification](../../tasks/ACCOUNT-001/RESULT.md). Git absent; PostgreSQL-specific gate pending environment.
