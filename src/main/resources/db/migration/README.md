# Application migrations

Flow 05 adds `V7__create_telegram_integration.sql`: private binding/challenge, schedule, immutable assignment/result, outgoing queue and update receipt. V1–V6 unchanged; latest schema version 7. PostgreSQL still needs its explicit test gate; no production migration performed. No bot token/webhook secret is stored by this migration.

Flows 03/04: `V4__extend_review_history_and_sessions.sql` adds source history, streaks and pinned review sessions; Java `src/main/java/db/migration/V5__Backfill_web_mistake_history.java` backfills historical wrong web responses from their original saved JSON; `V6__create_quick_matches.sql` adds rooms/players/answers. V1–V3 remain unchanged. Existing queue count/due dates are preserved by V5. Both fresh startup and a populated V3 upgrade are tested on H2; PostgreSQL needs a dedicated test DB. See `.ai/tasks/REVIEW-MATCH-001/RESULT.md`.

V4 extends review history/sessions. V5 Java (`src/main/java/db/migration/V5__Backfill_web_mistake_history.java`) backfills saved wrong web submissions, preserving counts/due dates. V6 creates rooms, shared question assignments, players and answers. V1–V3 remain unchanged. Fresh and V3 upgrade paths pass H2 tests; PostgreSQL remains unverified. No production database was migrated.

`V3__create_learning_and_review_inbox.sql` implements SRS flow 02 and the minimum review inbox integration. Published questions are versioned and immutable through application writes; append a new UUID/revision instead of editing assigned content. Lesson/attempt order positions are zero-based in DB; API positions are one-based. Offline examples are outside application resources and never auto-loaded.

`V2__create_accounts_and_learning_preferences.sql` implements SRS flow 01. V2 avoids collision with existing isolated reference V1 when profiles combine. Future changes use reviewed `V<version>__<description>.sql`; Flyway validates checksums and Hibernate uses `validate`, never `update`. Never edit an applied migration or apply production migrations from this task.

The isolated reference schema is in `src/reference/resources/db/reference/` and is not included in a normal artifact. Database configuration: `.ai/DATABASE.md`.
