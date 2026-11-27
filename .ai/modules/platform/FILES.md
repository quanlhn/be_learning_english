# Platform files

| Source (relative to root) | Responsibility | Verification |
|---|---|---|
| `src/main/java/com/learningenglish/documentation/*`, `src/test/java/com/learningenglish/documentation/OpenApiContractIT.java` | Real-route OpenAPI examples, health/logout/status/schema contracts and explicit export to docs/swagger.json |
| `src/main/java/com/learningenglish/shared/time/TimeConfiguration.java` | UTC Clock and scheduling infrastructure; feature job is conditional | ReviewFlowIT, MatchFlowIT |
| `src/main/java/com/learningenglish/shared/json/SnapshotJson.java` | Stable response snapshots, safe generic serialization errors | ReviewFlowIT, MatchFlowIT |
| `pom.xml`, `.mvn/wrapper`, `mvnw`, `mvnw.cmd` | Dependencies, package, unit/integration lifecycle, isolated reference profile | Maven verify |
| `src/main/java/com/learningenglish/LearningEnglishApplication.java` | Component/auto configuration and startup | ApplicationIT |
| `src/main/java/com/learningenglish/shared/error/ApiExceptionHandler.java` | High-priority safe ProblemDetail errors and field violations | ReferenceItemIT |
| `src/main/java/com/learningenglish/shared/error/ResourceNotFoundException.java` | Missing resource signal | ReferenceItemServiceTest/IT |
| `src/main/resources/application*.yml` | Required datasource, profiles, health, logging privacy, docs and session timeout/cookie policy | ApplicationIT, ProductionIsolationIT, AccountFlowIT |
| `src/test/resources/application*.yml` | H2 default and explicit PostgreSQL test opt-in | Integration suite |
| `src/test/java/com/learningenglish/ApplicationIT.java` | Health, OpenAPI and default demo exclusion | Failsafe |

Verified 2026-11-19. Concrete outcomes: [RESULT](../../tasks/INIT-001/RESULT.md).
