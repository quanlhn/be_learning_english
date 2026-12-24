# Database — verified 2026-11-19, REVIEW-MATCH-001

2026-12-24 TELEGRAM-SCHEDULE-003 adds [V17](../src/main/resources/db/migration/V17__extend_telegram_schedule.sql), approved by the owner: 1–10 questions, up to 6 times in local_time, reminder_minutes, quiet_from/quiet_to, telegram_delivery.remind_at, outgoing method editMessageReplyMarkup, two lookup indexes. V2–V16 unchanged. Tested on H2 and on a scratch PostgreSQL 18, also as an upgrade with rows; not applied to any owner database. [RESULT](tasks/TELEGRAM-SCHEDULE-003/RESULT.md).

2026-12-23 LEARNING-MODULE-002 adds [V16](../src/main/resources/db/migration/V16__extend_learning_lessons.sql): lesson theory/order/key, retired question versions, learner lesson notes and `learning_content_source`. V2–V15 unchanged. Current schema version is 16; applied to local PostgreSQL only. [RESULT](tasks/LEARNING-MODULE-002/RESULT.md).

2026-12-23 UI-OVERHAUL-001 adds [V15](../src/main/resources/db/migration/V15__add_account_avatar.sql): nullable avatar key on learner_account. V2–V14 unchanged. Current schema version is 15; applied to local PostgreSQL only. [RESULT](tasks/UI-OVERHAUL-001/RESULT.md).

2026-12-23 ACADEMIC-COLLOCATION-001 adds [V14](../src/main/resources/db/migration/V14__create_vocabulary_collocation.sql): vocabulary_collocation (entry_id PK/FK, source number, component words/POS, phrase POS, pattern). Collocation entries may have no sense. V2–V13 unchanged. Current schema version is 14. Local PostgreSQL `learning_english` migrated V13→V14 and imported/replayed 2,468 collocations on 2026-12-23. [RESULT](tasks/ACADEMIC-COLLOCATION-001/RESULT.md).


2026-11-30 VOCABULARY-GENERATION-001 adds [V10](../src/main/resources/db/migration/V10__create_vocabulary_generation.sql): vocabulary_generation_run (specification/plan/hash/state/review timestamp), vocabulary_generated_lesson and vocabulary_question_origin (source context plus draft/published question version). V2–V9 unchanged. Generate/publish share the vocabulary guard and one write transaction; learning authoring appends versions and changes only generated lessons' current references. Draft sources are not automatically approved. Current schema version is 10; V9-era notes below are historical. [Guide](../docs/VOCABULARY-GENERATION.md), [RESULT](tasks/VOCABULARY-GENERATION-001/RESULT.md).

2026-11-30 VOCABULARY-IMPORT-001 adds [V9](../src/main/resources/db/migration/V9__create_vocabulary_catalog.sql): vocabulary_entry/sense/pronunciation/topic/sense_context plus source/import_batch/import_record and a module-only import guard. JDBC import reads/validates files before one data transaction, deduplicates content, preserves original occurrences and replays checksum/version batches without writes. New senses DRAFT, source licensing UNVERIFIED; no learning question/API change. Actual PostgreSQL local `learning_english` migrated V8→V9 and imported/replayed 3,092 CSV records. [Module](modules/vocabulary/SUMMARY.md), [guide](../docs/VOCABULARY-IMPORT.md), [RESULT](tasks/VOCABULARY-IMPORT-001/RESULT.md). V2–V8 unchanged. Current schema version is 9; prior notes below are historical.

2026-11-27 JWT-ACCESS-001 supersedes opaque tokens: HS256 JWT carries account UUID/email/roles and standard lifetime/issuer/audience/jti claims. JWT_SECRET (Base64, at least 32 random bytes) required. V8 hash registry still enforces expiry/owner/revocation; no new migration or dependency. [Guide](../docs/AUTHENTICATION.md), [RESULT](tasks/JWT-ACCESS-001/RESULT.md). Earlier dated auth notes are historical.

2026-11-27 ACCESS-TOKEN-001: register/login return expiring opaque Bearer tokens; private APIs no longer use session/CSRF, no refresh token. Additive V8 stores token hashes/expiry/revocation, V1–V7 unchanged. [Guide](../docs/AUTHENTICATION.md), [RESULT](tasks/ACCESS-TOKEN-001/RESULT.md). Prior dated notes are historical.

2026-11-20 TELEGRAM-001 adds only [V7](../src/main/resources/db/migration/V7__create_telegram_integration.sql): guard, unique linked identity, hashed expiring challenges, weekly schedule/next slot, pinned deliveries/results, durable outgoing/ACK/retry and unique webhook receipts. V1–V6 unchanged. Telegram guard -> owner lock serializes internal mutations; no network I/O under those locks. [ADR](decisions/0005-telegram-webhook-deliveries-and-openapi.md), [current upgrade/test evidence](tasks/TELEGRAM-001/RESULT.md).

V4 extends review with schedule streak/source fields, history and fixed sessions/entries/responses. Web lesson/submission pointers become nullable for non-web sources. V5 Java migration (`src/main/java/db/migration/V5__Backfill_web_mistake_history.java`) parses prior saved web responses and backfills every wrong event without changing queue count/due date; an upgrade integration test starts at V3. V6 persists room configuration/members/common versions/timing and private answers/receipts, with per-room/player/request/position uniqueness. V1–V3 are unchanged. [Decision](decisions/0004-review-schedule-and-quick-matches.md), [current evidence](tasks/REVIEW-MATCH-001/RESULT.md).

Review writes take owner lock. Room operations take room lock first; finalization acquires all involved owner locks sorted by UUID before review updates. Creation replay never takes an existing-room lock while holding its owner lock. No cross-room owner lock inversion; concurrent rooms and rollback/retry are integration-tested. Read due schedules/history remain owner-only. New Java migration needs classpath db/migration scanning, verified in tests and artifact inspection.

[V3](../src/main/resources/db/migration/V3__create_learning_and_review_inbox.sql) adds published lessons/topics, immutable approved question versions (private JSON), ordered lesson references, per-owner attempts with frozen references, immutable result snapshots and unique owner/knowledge review inbox. Composite FKs tie submission and review source to the correct owner; uniqueness covers start request, answer request and attempt/position. Catalog/owner-lesson/review-due indexes support reads. No new dependency or change to V1/V2.

Learning writes lock account through its service, then owned attempt; review upsert joins the same transaction with MANDATORY propagation. Concurrent duplicate/start/upsert and rollback after flushed response are integration-tested. Read DTOs hide private rules/transcript until valid submit. Author content must remain append-only by version ID; [offline examples](../examples/README.md) are never auto-executed or included in the JAR. [Current evidence](tasks/LEARNING-001/RESULT.md).

PostgreSQL/JPA, configured by required DB_URL/DB_USERNAME/DB_PASSWORD. Flyway clean-disabled and validate-on-migrate, Hibernate ddl-auto=validate/open-in-view=false. Never edit applied migrations or run production migration from this task.

[Main V2](../src/main/resources/db/migration/V2__create_accounts_and_learning_preferences.sql):
- learner_account: UUID PK, normalized unique email varchar(254), password_hash varchar(255), nullable default_level, created_at timestamptz, optimistic version.
- account_study_level: account FK + study_area composite PK, english_level. Checks restrict B1/B2/C1/C2 and five supported areas.
- Email CHECK enforces lowercase/trim; service additionally uses Locale.ROOT normalization and input validation. Unique violation 23505 maps to duplicate-email conflict, closing insert races.
- Null default means incomplete setup. Missing override inherits current default at mapping time.

[AccountService](../src/main/java/com/learningenglish/account/AccountService.java) owns read/write transactions and maps inside transactions. @Version rejects overlapping stale writes; no HTTP ETag precondition contract or external effects.

Existing isolated [reference V1](../src/reference/resources/db/reference/V1__create_reference_item.sql) is immutable and included solely by Maven reference profile. Main starts at V2 to avoid version collision when locations combine; use separate disposable reference databases.

H2 tests execute Flyway, Hibernate validation, SQL uniqueness and stale-write checks. H2 does not prove PostgreSQL dialect/concurrency compatibility. localhost:5432 unavailable and no test DB credentials supplied; real PostgreSQL remains unverified. [Test command](TESTING.md), [evidence](tasks/ACCOUNT-001/RESULT.md). Production untouched.
