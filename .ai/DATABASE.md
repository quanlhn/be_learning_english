# Database — verified 2026-11-19, ACCOUNT-001

PostgreSQL/JPA, configured by required DB_URL/DB_USERNAME/DB_PASSWORD. Flyway clean-disabled and validate-on-migrate, Hibernate ddl-auto=validate/open-in-view=false. Never edit applied migrations or run production migration from this task.

[Main V2](../src/main/resources/db/migration/V2__create_accounts_and_learning_preferences.sql):
- learner_account: UUID PK, normalized unique email varchar(254), password_hash varchar(255), nullable default_level, created_at timestamptz, optimistic version.
- account_study_level: account FK + study_area composite PK, english_level. Checks restrict B1/B2/C1/C2 and five supported areas.
- Email CHECK enforces lowercase/trim; service additionally uses Locale.ROOT normalization and input validation. Unique violation 23505 maps to duplicate-email conflict, closing insert races.
- Null default means incomplete setup. Missing override inherits current default at mapping time.

[AccountService](../src/main/java/com/learningenglish/account/AccountService.java) owns read/write transactions and maps inside transactions. @Version rejects overlapping stale writes; no HTTP ETag precondition contract or external effects.

Existing isolated [reference V1](../src/reference/resources/db/reference/V1__create_reference_item.sql) is immutable and included solely by Maven reference profile. Main starts at V2 to avoid version collision when locations combine; use separate disposable reference databases.

H2 tests execute Flyway, Hibernate validation, SQL uniqueness and stale-write checks. H2 does not prove PostgreSQL dialect/concurrency compatibility. localhost:5432 unavailable and no test DB credentials supplied; real PostgreSQL remains unverified. [Test command](TESTING.md), [evidence](tasks/ACCOUNT-001/RESULT.md). Production untouched.
