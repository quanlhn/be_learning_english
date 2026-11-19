# INIT-001 — Initialize learning English backend

Date: 2026-11-19. Scope authorized by ONBOARDING.md and the request to execute it.

## Acceptance
- Create a Maven Spring Boot modular monolith, PostgreSQL/JPA/Flyway, Jakarta validation, Actuator and OpenAPI.
- Supply a technical reference module with DTOs, mapping, transactions, error handling and unit/integration tests; exclude its API and schema from production.
- Reuse the existing AI starter kit; complete documentation, patterns, memory, prompts and safe helper scripts.
- Execute feasible build/test/startup checks and record exact outcomes, including infrastructure blockers.

## Decisions and constraints
- No existing Java source or build file; project name `be-learning-english`, package `com.learningenglish` inferred from workspace.
- Maven 3.9.16 currently uses JDK 17.0.12; PATH Java is 25.0.1. Target Java 17 LTS for reproducible builds with installed Maven and JUnit 5.
- Prefer stable Spring Boot 3.5 with compatible springdoc 2.x: retain the requested JUnit 5 stack. Verify actual artifacts before pinning.
- Docker daemon unavailable; do not install or modify infrastructure. Use H2 only in tests for fast integration coverage; offer an explicit PostgreSQL integration profile against a dedicated test database, with no production defaults.
- No Git repository: preserve existing starter files, keep a baseline under ignored `.ai/generated/`, and review changes against it. Do not initialize or commit Git implicitly.
- No authentication or business features. Default HTTP binding is loopback. Reference implementation belongs in `src/reference`, activated by the Maven `reference` profile; normal build excludes reference source, migrations and endpoints.

## Work
1. Verify generator/toolchain/dependency compatibility and obtain official scaffold in an isolated generated folder.
2. Create runtime configuration, reference source, migration and meaningful tests.
3. Complete source-linked project docs, reference patterns, module memory, missing skill, prompts and helpers.
4. Run compile, unit/integration tests, packaging, startup, health and documentation checks; review baseline diff and record limitations in RESULT.md.
