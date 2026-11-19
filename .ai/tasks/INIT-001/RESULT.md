# INIT-001 — Initialization result

Date: 2026-11-19. Implementation complete; PostgreSQL-specific execution remains blocked by unavailable test database. No production database, deployment, Git initialization or commit was performed.

## Delivered behavior and files

- [pom.xml](../../../pom.xml), official `mvnw`/`mvnw.cmd`/`.mvn/wrapper`: Java 17, Maven 3.9.16 wrapper, Boot 3.5.16, MVC/JPA/Validation/Actuator, PostgreSQL/Flyway, springdoc 2.10.0, JUnit 5/Mockito, H2 test-only, Surefire/Failsafe. Official Initializr 4.1.2 scaffold deliberately adapted to Boot 3.5 to meet the requested JUnit 5 stack; see [ADR](../../decisions/0001-bootstrap.md).
- `src/main`: application entry point, shared safe ProblemDetail handler/missing-resource exception, base/local/dev/prod configuration, main migration policy. Loopback HTTP default, health only via Actuator, no business schema or auth implementation, production docs disabled, Hibernate validation and Flyway clean protection.
- `src/reference` and `src/reference-test`: technical item example with controller, service transactions, repository/entity, validated DTOs, mapper, isolated migration, unit/integration/prod-isolation tests. Included solely by Maven `-Preference`; Spring `reference & !prod` guards its beans. Normal clean artifact excludes it.
- `src/test`: H2 test configuration, explicit `postgres-test` configuration using TEST_DB_* and standard application smoke tests.
- `.gitignore`, `.env.example`, [README](../../../README.md), [Vietnamese setup guide](../../../README-CODEX-SETUP.md), AGENTS, completed `.ai` maps/dependency/testing/environment docs, ten source-linked patterns, platform/reference memory, ADR and task records.
- `.agents/skills/spring-module-memory/SKILL.md` added; four existing skills retained. Prompt entry points and missing review/refactor/memory prompts added while preserving the numbered prompts. Three new report helpers plus existing inventory and safer Git-change report; no runtime dependency added for scripts.

## Executed checks

Commands below ran from project root. Maven used `-Dmaven.repo.local=.ai/generated/m2` to keep downloaded dependencies in the workspace. Logs/generated reports are ignored local evidence, not committed artifacts.

| Gate | Exact command/check | Observed result |
|---|---|---|
| Toolchain | `java -version`; `mvn -version` | PATH Java 25.0.1; Maven 3.9.16 uses JDK 17.0.12 |
| Generator | `curl.exe --fail --silent --show-error` against Initializr metadata and starter.zip (query recorded in ADR/dependency docs) | Downloaded official metadata/scaffold/wrapper; source retained under `.ai/generated` |
| Compile/package/unit/integration/reference migration | `mvn -B -ntp '-Dmaven.repo.local=.ai/generated/m2' -Preference clean verify` | **Passed**: 2 unit + 8 integration, 0 failures/errors/skips; Flyway applied V1 and validation succeeded on H2 |
| Standard build/compile/package/integration | `mvn -B -ntp '-Dmaven.repo.local=.ai/generated/m2' clean verify` | **Passed**: 2 integration tests, no unit tests in the standard skeleton; normal JAR produced |
| Wrapper | `$env:MAVEN_USER_HOME = Join-Path (Get-Location) '.ai/generated/maven-home'; .\mvnw.cmd --version` | **Passed**, downloaded and ran Maven 3.9.16 with Java 17 |
| Artifact contents | JDK 17 `jar.exe tf target/be-learning-english-0.0.1-SNAPSHOT.jar`, checked for `/reference/`, `db/reference`, `BOOT-INF/lib/h2-` | **Passed**, none present |
| Real HTTP startup | `& .ai/generated/smoke-startup.ps1` | **Passed**, standard JAR via PropertiesLauncher with external test config/H2, bound loopback port 18080; health UP, OpenAPI 3.1.0/200, Swagger 200, reference 404. Created Java process stopped in finally. This is not PostgreSQL startup |
| Report helpers | Python 3.11.9 executable: `.ai/scripts/repo_inventory.py`, `module_index.py`, `check_memory.py`, `task_summary.py`; `-m py_compile` for all five helpers | **Passed**; JSON reports generated, syntax valid. Mtime heuristic reported no newer source at that check |
| Git report safeguards | Python `git_change_report.py --task ../escape`; `--task INIT-002 --base HEAD` | Invalid task rejected; no-Git error reported; no RESULT created. Successful diff reporting **not run** without Git repository/base commit |
| Skill validator | Python `.../skill-creator/scripts/quick_validate.py .agents/skills/spring-module-memory` | **Blocked**: installed Python lacks PyYAML. No dependency installed solely for validation; basic frontmatter/name/description reviewed by local standard-library checker |
| Documentation/review | Python `.ai/generated/review-bootstrap.py`; manual source review and comparison with saved starter baseline | Source links/frontmatter checked; starter changes recorded in `.ai/generated/starter-changes.diff`. Git diff unavailable because workspace has no `.git`; new source/config reviewed directly |
| Real PostgreSQL migration/driver/startup | Documented `mvn -Preference '-Dspring.profiles.include=postgres-test' clean verify` with dedicated TEST_DB_* | **Blocked / not run**, no PostgreSQL test DB/credentials supplied; Docker daemon unavailable |
| Coding style plugin | No tool selected | **Not run**; formatting reviewed, no extra lint dependency introduced |

## Failures resolved during initialization

- Initial network-restricted downloads failed; approved network execution downloaded dependencies successfully.
- First reference integration run failed because Boot's ProblemDetails advice handled validation before the project advice, omitting `errors`. Added explicit highest advice priority and reran: all reference tests passed.
- Sandbox retry could not clean target generated by the approved build; approved build execution succeeded. No source workaround or validation disablement was used.
- Initial documentation-link check identified the not-yet-created RESULT links; completed this record and reran the check.

## Evidence and remaining limits

Local evidence: `.ai/generated/reference-build.log`, `standard-build.log`, `reference-unit-reports`, `reference-integration-reports`, `wrapper-check.log`, `startup-result.json`, `startup.log`, `starter-changes.diff`, `test-summary.json`. Normal build reports remain in `target/failsafe-reports`.

PostgreSQL provision and real database verification remain the only runtime gate not executed. H2 PostgreSQL mode does not prove PostgreSQL dialect/concurrency behavior. Use a dedicated disposable database for the optional reference suite: it creates a table and inserts sample rows. Always `clean` when switching Maven profiles; never deploy reference artifacts. No authentication/business feature exists yet; access policy is a separate task.

Memory updated: INDEX, overview/architecture/conventions/database/API/security/dependencies/environments/testing, patterns, platform/reference SUMMARY/FILES/LOGIC/HISTORY, ADR and this task. Module templates intentionally retain fill-in fields for future modules. Existing `.codex`, `.vscode` and ONBOARDING instructions were not modified. Commit: no Git repository.
