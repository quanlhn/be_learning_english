# Testing — verified 2026-11-27, JWT-ACCESS-001

2026-12-23 ACADEMIC-COLLOCATION-001: `mvn clean verify` passed 210 tests (89 unit + 121 integration), zero failures/errors/skips. The reference profile was not run.


2026-11-30 VOCABULARY-GENERATION-001: `mvn clean verify` passed 172 tests (70 unit + 102 integration); `mvn -Preference clean verify` passed 180 (72 + 108), zero failures/errors/skips. Covers authoring transaction contract, deterministic plans, filters, drafts, hash review/tamper checks, replay/conflict, concurrent generate/publish, rollback and existing HTTP learning/pinned results. Actual local PostgreSQL V9→V10, preview/generation/replay/show and importer replay also passed; publication of unreviewed local content was not performed. [RESULT](tasks/VOCABULARY-GENERATION-001/RESULT.md). Earlier counts are historical.

2026-11-30 VOCABULARY-IMPORT-001: `mvn clean verify` passed 158 tests (65 unit + 93 integration); `mvn -Preference clean verify` passed 166 (67 + 99), zero failures/errors/skips. Covers supplied CSVs, malformed input, rollback, concurrent replay and V8→V9 preservation. Packaged importer/check/replay also ran on actual PostgreSQL local `learning_english`. [RESULT](tasks/VOCABULARY-IMPORT-001/RESULT.md). Older counts below are historical.

Run from repository root (Java 17+, Maven 3.9.16 or wrapper):

```powershell
.\mvnw.cmd -Preference clean verify
.\mvnw.cmd clean verify
```

Surefire runs *Test, Failsafe runs *IT during verify; test alone omits integration checks. Always clean when switching reference profile. Current standard: 145 tests (57 unit + 88 integration); reference: 153 (59 + 94), all passed, zero skipped. Exact commands/evidence: [RESULT](tasks/JWT-ACCESS-001/RESULT.md). Reports: target/surefire-reports and target/failsafe-reports.

- JwtAccessTokenCodecTest covers independent JCA signature verification, exact expiry/future issuance, wrong key, tampering, rejected algorithms/header extensions, issuer/audience/claims, duplicate/trailing JSON, malformed/oversized/noncanonical JWT and missing/weak key configuration. AccountFlowIT additionally rejects signed JWTs without a registry row or with mismatched owner.
- AccountServiceTest/AccountFlowIT/AccessTokenTest cover normalization/passwords, opaque Bearer issuance/hash-only storage/expiry/revocation, independent logins, no-store responses, rejection of legacy sessions/query tokens, UUID ownership, level settings and account error contracts; [current result](tasks/JWT-ACCESS-001/RESULT.md).
- TelegramTimesTest/TelegramFormatTest/TelegramHttpGatewayTest cover IANA/DST, complete numbered syntax/all scored interactions, Unicode chunking, safe provider errors and 429.
- TelegramFlowIT uses real H2/JPA/security and concurrent requests for hashed links/expiry/reuse, cross-account binding, exact webhook secret, schedule/due/new selection/pause/unlink, late pinned replies, incomplete tests, rollback/update dedup, audio and outgoing recovery. Provider is mocked; no live message sent.
- TelegramHttpIT starts actual Tomcat and JDK HttpClient Bearer flow through register/levels/link/secret webhook/schedule/send/grade/replay/history/review/unlink, then closes context.
- OpenApiContractIT checks every real controller route, local refs, request/response example fields/enums/bounds and webhook security. `-Dopenapi.export=docs/swagger.json` exports the document; use reference profile for optional labelled examples. Standard verify does not overwrite it.
- QuestionGraderTest/QuestionCodecTest cover seven interactions, approved variants, complete payloads, explicit normalization and fail-closed reviewed content.
- LearningFlowIT covers all six flow 02 ACs, catalog/filter/progress, transcript privacy, resume/retry/ownership, version changes, media failure/no write and offline SQL examples.
- LearningAtomicityIT uses real transactions/locks/threads for concurrent start/answer dedup and cross-attempt review upsert. A spy on the ultimate target simulates review failure without removing the transactional proxy; flushed answer and progress rollback together.
- LearningHttpIT starts real Tomcat on a random loopback port, uses JDK HttpClient Bearer tokens and verifies account -> lesson -> retry -> inbox/result -> logout. Context closes after class.
- ReviewSchedulePolicyTest/ReviewFlowIT cover intervals, due filters, variant/hint tracking, original-result replay, owner isolation, concurrent submissions, source history and schedule reset.
- MatchRankingTest/MatchFlowIT cover ties, common deadlines, host/member boundaries, reconnect/capacity, concurrent creates/answers/finalizers, private mistakes, scheduled completion and rollback/retry.
- QuestionBankIT exercises real approved content selection; ReviewHistoryMigrationIT upgrades V3 data to V6 and checks backfilled web history/count/due preservation.
- ReviewMatchHttpIT uses real Tomcat and two independently authenticated Bearer clients through match -> shared board/private errors -> review -> retry/history/next due.
- ApplicationIT and optional reference integration tests retain security filters; prod absence is checked with an authenticated learner. Main V2–V10 and optional reference V1 validate together; current version is 10. V5 is a classpath Flyway Java migration.

Default test datasource is H2 PostgreSQL mode, never the application DB_* credentials. To run against an existing dedicated disposable PostgreSQL test database, export TEST_DB_URL, TEST_DB_USERNAME, TEST_DB_PASSWORD and run:

```powershell
.\mvnw.cmd -Preference '-Dspring.profiles.include=postgres-test' clean verify
```

This applies migrations and inserts fixtures; never point it at production/dev data. Fixtures use unique IDs/keys (including remapped offline sample IDs) so repeat runs do not overwrite curated content. No cleanup/drop or Docker/Testcontainers dependency is configured. H2 success does not prove PostgreSQL behavior; explicit real-DB evidence is required.

Standard artifact must include V2/V3/V4/V6/V7/V8/V9/V10 SQL, V5 Java migration and business modules, but no reference source/schema, H2, test resources, raw CSVs or offline examples. No style plugin selected; formatting/diffs reviewed. Production migrations/deployment are not checks performed by this task. Token expiry is tested with controlled clock/entity timestamps, including the exact boundary; no one-hour real-time wait. Media fixtures test contracts, not actual speech/audio playback.
