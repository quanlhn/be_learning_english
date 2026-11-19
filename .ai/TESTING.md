# Testing — verified 2026-11-19

ACCOUNT-001 adds [AccountServiceTest](../src/test/java/com/learningenglish/account/AccountServiceTest.java) and [AccountFlowIT](../src/test/java/com/learningenglish/account/AccountFlowIT.java), exercising real security filters and persistence. Covers SRS flow 01 ACs, input/duplicate errors, generic login failure, UUID ownership, actual CSRF handshake/session rotation, credential erasure, logout/returnTo, Unicode password integrity and optimistic stale writes. Current results: [ACCOUNT-001](tasks/ACCOUNT-001/RESULT.md).

Reference requests authenticate as LEARNER with CSRF; filters are never disabled. Prod isolation probes authenticate to prove 404 rather than an authorization failure. Main V2/optional V1 coexist; Flyway current version is 2. Session invalidation tests simulate expired/removed sessions; the full 30-minute idle timeout is configured, not waited out by tests.

Run from project root using Java 17+ and Maven 3.9.16 (or wrapper):

```powershell
.\mvnw.cmd clean compile
.\mvnw.cmd -Preference clean verify
.\mvnw.cmd clean verify
```

Surefire executes `*Test` unit tests; Failsafe executes `*IT` during `verify`. `mvn test` alone does not execute integration tests. Reference build has two service unit tests, two platform integration tests, five reference integration tests and one production isolation test. Test reports: `target/surefire-reports`, `target/failsafe-reports`.

H2 test scope uses PostgreSQL mode with real JPA, Flyway migration and MockMvc. [ReferenceItemIT](../src/reference-test/java/com/learningenglish/reference/ReferenceItemIT.java) covers roundtrip persistence, DTO validation, 404, malformed input, migration validation and OpenAPI. [ProductionIsolationIT](../src/reference-test/java/com/learningenglish/reference/ProductionIsolationIT.java) covers disabled demo/docs. [ApplicationIT](../src/test/java/com/learningenglish/ApplicationIT.java) checks health/docs and default demo absence.

To run the same integration suite against an **existing dedicated disposable PostgreSQL test database**, export `TEST_DB_URL`, `TEST_DB_USERNAME`, `TEST_DB_PASSWORD`, then:

```powershell
.\mvnw.cmd -Preference '-Dspring.profiles.include=postgres-test' clean verify
```

This executes migrations and inserts data. Never supply production/development DB credentials. No automatic cleanup/drop is configured. H2 success does not establish PostgreSQL compatibility. Docker/Testcontainers is not required or installed by this project.

Production artifact isolation: run `clean verify` without Maven reference profile, inspect JAR to ensure no `/reference/`, `db/reference` or H2 library entries. Startup without external DB can be checked on the test classpath with `spring-boot:run`, `-Dspring-boot.run.useTestClasspath=true`, `-Dspring-boot.run.profiles=test`; packaged startup requires PostgreSQL. No code style plugin selected. See [actual evidence](tasks/INIT-001/RESULT.md).
