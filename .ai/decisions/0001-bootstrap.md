# ADR 0001 — Minimal Spring Boot foundation

Accepted for INIT-001 on 2026-11-19 by the user's request to execute ONBOARDING.md; no pre-existing business code.

- Java 17 LTS matches Maven's installed JDK; PATH Java 25 differs, so document JAVA_HOME explicitly. Boot 3.5.16 preserves requested JUnit 5; stable Boot 4.x is available but has a different default test stack. Verify artifacts and tests before calling the combination usable.
- Official Initializr scaffold/wrapper reused; Initializr no longer offers 3.5, so adapt the generated 4.1.2 POM to the verified Boot 3 dependency layout. Springdoc 2.10.0 follows its compatibility matrix.
- Modular monolith/package by feature, explicit small mapper, DTO records, ProblemDetail errors. No success envelope or generic base framework.
- PostgreSQL/JPA/Flyway as requested. H2 test scope is the minimum test infrastructure without Docker; real PostgreSQL verification remains a separate gate. No production migrations executed.
- Reference implementation has its own Maven source/resource/test profile. This avoids shipping unauthenticated demo endpoints or demo schema in production. `clean` is mandatory when switching profiles to avoid stale output. Spring profile guard excludes demo beans under prod as a second boundary.
- No auth implementation, business feature, provisioning, deployment or Git initialization. Default loopback binding; keep future access-control decisions explicit.

Consequences: developers must distinguish Maven `-Preference` (include example code) from Spring `reference` (activate example beans). Reference databases are disposable and separate from application databases. Production packages are always built without `-Preference`. Revisit runtime/dependency baseline in a separately authorized upgrade task.
