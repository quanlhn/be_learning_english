# Testing — verified 2026-11-19, REVIEW-MATCH-001

Run from repository root (Java 17+, Maven 3.9.16 or wrapper):

```powershell
.\mvnw.cmd -Preference clean verify
.\mvnw.cmd clean verify
```

Surefire runs *Test, Failsafe runs *IT during verify; test alone omits integration checks. Always clean when switching reference profile. Current standard: 104 tests (37 unit + 67 integration); reference: 112 (39 + 73), all passed, zero skipped. Exact commands/evidence: [RESULT](tasks/REVIEW-MATCH-001/RESULT.md). Reports: target/surefire-reports and target/failsafe-reports.

- AccountServiceTest/AccountFlowIT cover normalization/passwords/session-CSRF, UUID ownership, level settings and account error contracts; [historical account result](tasks/ACCOUNT-001/RESULT.md).
- QuestionGraderTest/QuestionCodecTest cover seven interactions, approved variants, complete payloads, explicit normalization and fail-closed reviewed content.
- LearningFlowIT covers all six flow 02 ACs, catalog/filter/progress, transcript privacy, resume/retry/ownership, version changes, media failure/no write and offline SQL examples.
- LearningAtomicityIT uses real transactions/locks/threads for concurrent start/answer dedup and cross-attempt review upsert. A spy on the ultimate target simulates review failure without removing the transactional proxy; flushed answer and progress rollback together.
- LearningHttpIT starts real Tomcat on a random loopback port, uses JDK HttpClient cookies/CSRF and verifies account -> lesson -> retry -> inbox/result -> logout. Context closes after class.
- ReviewSchedulePolicyTest/ReviewFlowIT cover intervals, due filters, variant/hint tracking, original-result replay, owner isolation, concurrent submissions, source history and schedule reset.
- MatchRankingTest/MatchFlowIT cover ties, common deadlines, host/member boundaries, reconnect/capacity, concurrent creates/answers/finalizers, private mistakes, scheduled completion and rollback/retry.
- QuestionBankIT exercises real approved content selection; ReviewHistoryMigrationIT upgrades V3 data to V6 and checks backfilled web history/count/due preservation.
- ReviewMatchHttpIT uses real Tomcat and two independent cookie/CSRF browser sessions through match -> shared board/private errors -> review -> retry/history/next due.
- ApplicationIT and optional reference integration tests retain security filters; prod absence is checked with an authenticated learner. Main V2–V6 and optional reference V1 validate together; current version is 6. V5 is a classpath Flyway Java migration.

Default test datasource is H2 PostgreSQL mode, never the application DB_* credentials. To run against an existing dedicated disposable PostgreSQL test database, export TEST_DB_URL, TEST_DB_USERNAME, TEST_DB_PASSWORD and run:

```powershell
.\mvnw.cmd -Preference '-Dspring.profiles.include=postgres-test' clean verify
```

This applies migrations and inserts fixtures; never point it at production/dev data. Fixtures use unique IDs/keys (including remapped offline sample IDs) so repeat runs do not overwrite curated content. No cleanup/drop or Docker/Testcontainers dependency is configured. H2 success does not prove PostgreSQL behavior; explicit real-DB evidence is required.

Standard artifact must include V2/V3/V4/V6 SQL, V5 Java migration and business modules, but no reference source/schema, H2, test resources or offline examples. No style plugin selected; formatting/diffs reviewed. Production migrations/deployment are not checks performed by this task. Full 30-minute session expiry is not waited out; invalidation/reauthentication behavior is tested. Media fixtures test contracts, not actual speech/audio playback.
