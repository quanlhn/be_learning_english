# Platform foundation

Verified 2026-11-20 TELEGRAM-001: `documentation` now enriches Springdoc with complete request/success/error examples, health/logout and unique module schemas; [Swagger](../../../docs/swagger.json) is exported/validated from real routes by OpenApiContractIT. Base YAML adds optional disabled Telegram env wiring. Latest main migration V7; [current evidence](../../tasks/TELEGRAM-001/RESULT.md). No framework/dependency change.

Verified 2026-11-19, REVIEW-MATCH-001; working tree, no task commit. Owns startup, environment configuration, central errors, health/docs, shared UTC Clock/scheduling enablement and SnapshotJson. Authentication/business ownership belongs to [account](../account/SUMMARY.md); session cookie/timeout policy unchanged.

Source: `src/main/java/com/learningenglish/LearningEnglishApplication.java`, `shared/error`, `src/main/resources/application*.yml`; dependencies in [pom.xml](../../../pom.xml). Tests: `src/test/java/com/learningenglish/ApplicationIT.java`.

External boundary: PostgreSQL through required DB_* variables; H2 is test-only. Reference module is omitted from normal artifact. Main migrations reach V6, including Java V5. See [FILES](FILES.md), [LOGIC](LOGIC.md), [history](HISTORY.md), [bootstrap evidence](../../tasks/INIT-001/RESULT.md), [current evidence](../../tasks/REVIEW-MATCH-001/RESULT.md).
