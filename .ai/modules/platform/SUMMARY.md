# Platform foundation

Verified 2026-11-19, ACCOUNT-001; no Git commit. Owns application startup, environment configuration, central errors and technical health/docs endpoints. Authentication/business ownership belongs to [account](../account/SUMMARY.md); platform includes session cookie/timeout configuration.

Source: `src/main/java/com/learningenglish/LearningEnglishApplication.java`, `shared/error`, `src/main/resources/application*.yml`; dependencies in [pom.xml](../../../pom.xml). Tests: `src/test/java/com/learningenglish/ApplicationIT.java`.

External boundary: PostgreSQL through required DB_* variables; H2 is test-only. Reference module is omitted from normal artifact. See [FILES](FILES.md), [LOGIC](LOGIC.md), [history](HISTORY.md), [bootstrap evidence](../../tasks/INIT-001/RESULT.md), [current evidence](../../tasks/ACCOUNT-001/RESULT.md).
