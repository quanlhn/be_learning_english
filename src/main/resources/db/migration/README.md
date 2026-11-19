# Application migrations

`V2__create_accounts_and_learning_preferences.sql` implements SRS flow 01. V2 avoids collision with existing isolated reference V1 when profiles combine. Future changes use reviewed `V<version>__<description>.sql`; Flyway validates checksums and Hibernate uses `validate`, never `update`. Never edit an applied migration or apply production migrations from this task.

The isolated reference schema is in `src/reference/resources/db/reference/` and is not included in a normal artifact. Database configuration: `.ai/DATABASE.md`.
