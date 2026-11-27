# Reference history

## 2026-11-27 | ACCESS-TOKEN-001
- Optional reference test clients now use issued Bearer tokens and expect migration V8; reference production isolation retained. Export includes two explicitly labelled reference operations.
- Full standard 136 / reference 144 tests passed (zero failure/error/skip); real PostgreSQL and production migration not run. [RESULT](../../tasks/ACCESS-TOKEN-001/RESULT.md). No commit.

## 2026-11-20 | TELEGRAM-001
- Migration assertion V7; runtime/source/V1 unchanged. Consolidated Swagger labels optional profiles. Reference suite 140 tests passed; standard artifact excludes it. [RESULT](../../tasks/TELEGRAM-001/RESULT.md).

## 2026-11-19 | REVIEW-MATCH-001
- ReferenceItemIT expects latest main migration version 6; reference V1/schema/runtime unchanged. All 112 tests with reference passed; standard JAR excludes the example. [RESULT](../../tasks/REVIEW-MATCH-001/RESULT.md).

## 2026-11-19 | LEARNING-001
- ReferenceItemIT expects current migration V3 alongside unchanged example V1 and account V2. Runtime example code/schema unchanged.
- Full security/prod isolation regression retained. [RESULT](../../tasks/LEARNING-001/RESULT.md).

## 2026-11-19 | ACCOUNT-001
- Updated integration tests to use authenticated LEARNER and CSRF; production probes still prove endpoints are absent (404), now after authentication.
- Flyway current version 2 accounts for main account schema alongside immutable reference V1. No reference runtime source/migration changes. [Results](../../tasks/ACCOUNT-001/RESULT.md).

## 2026-11-19 | INIT-001
- Added opt-in fictitious item API, concrete mapping/service, JPA entity/repository and isolated V1 migration.
- Added Mockito unit tests, MockMvc/Flyway/JPA integration tests and production profile isolation coverage.
- Build and observed results: [INIT-001 RESULT](../../tasks/INIT-001/RESULT.md). PostgreSQL is a separate verification gate; H2 is not proof of dialect compatibility. No Git repository/commit.
