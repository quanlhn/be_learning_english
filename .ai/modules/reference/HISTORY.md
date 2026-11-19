# Reference history

## 2026-11-19 | ACCOUNT-001
- Updated integration tests to use authenticated LEARNER and CSRF; production probes still prove endpoints are absent (404), now after authentication.
- Flyway current version 2 accounts for main account schema alongside immutable reference V1. No reference runtime source/migration changes. [Results](../../tasks/ACCOUNT-001/RESULT.md).

## 2026-11-19 | INIT-001
- Added opt-in fictitious item API, concrete mapping/service, JPA entity/repository and isolated V1 migration.
- Added Mockito unit tests, MockMvc/Flyway/JPA integration tests and production profile isolation coverage.
- Build and observed results: [INIT-001 RESULT](../../tasks/INIT-001/RESULT.md). PostgreSQL is a separate verification gate; H2 is not proof of dialect compatibility. No Git repository/commit.
