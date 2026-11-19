# ACCOUNT-001 — SRS flow 01 implementation result

Verified: 2026-11-19. Backend implementation complete; real PostgreSQL verification remains unavailable. Requirement source: [SRS v1.1](../../../SRS-Website-Hoc-Tieng-Anh.docx), flow 01 paragraphs 31–49; [traceability](REQUIREMENT.md), [plan](PLAN.md), [API/client guide](API.md), [decision](../../decisions/0002-account-session-and-levels.md).

## Behavior delivered

- Register email/password with pre-validation strip/lowercase normalization, SQL uniqueness and safe duplicate-field response. Store salted, versioned PBKDF2 hash only; auto sign in after transaction commit.
- JSON login/logout, browser session persistence, session-ID rotation, credential erasure, session-backed CSRF including authentication endpoints, 30-minute idle timeout and HttpOnly/Lax cookies (Secure in prod). Generic login failures; invalid/private sessions get 401; CSRF errors 403. No JWT/refresh tokens, permissive CORS, form redirects or insecure test filter bypass.
- Own UUID-derived profile and learning options. Persist default B1/B2/C1/C2 and optional per-area overrides for Vocabulary/Grammar/Pronunciation/Reading/Listening. Return effective levels using current default for omitted overrides; full PUT can remove overrides. Optimistic version rejects overlapping stale writes.
- First authentication -> SELECT_LEVEL; configured login -> TODAY or requested symbolic returnTo. No arbitrary redirect URL. Telegram remains an optional client navigation after level save; no prerequisite Telegram state is introduced. Its bot integration and Today/learning/review/rooms UI/data belong to other flows/repos.
- SRS AC-01.01 verified: register, save B2, no Telegram API requirement, logout/login -> TODAY with B2 persisted. AC-01.02 verified: default B2 + Reading C1 -> Reading C1, Listening B2.

## Files and architecture

- New feature root: `src/main/java/com/learningenglish/account/`, including entity/repository/service/mapper, immutable request/response DTOs/enums, auth/profile controllers, domain error advice and OpenAPI documentation. `account/security/` owns managed security/filter errors and explicit session persistence. Detailed [file map](../../modules/account/FILES.md).
- `pom.xml`: added Boot-managed starter-security and test-scoped security-test (Security 6.5.11 resolved); no existing Java/Boot/dependency version upgraded.
- [Main V2 migration](../../../src/main/resources/db/migration/V2__create_accounts_and_learning_preferences.sql): account and per-area tables/checks/FK/unique/version. Existing isolated reference V1 is unchanged; V2 avoids collision when test/reference locations combine. No production migration executed.
- `src/main/resources/application.yml`, `application-prod.yml`: session policy and privacy-oriented logging settings. `db/migration/README.md` updated. No shared handler runtime source changes.
- New `AccountServiceTest` and `AccountFlowIT`; existing ApplicationIT/reference integration tests now use authenticated learner/CSRF when probing private demo paths. Filters remain enabled and prod exclusion still tested as authenticated 404.
- Updated INDEX, overview/architecture/conventions/API/database/security/dependencies/environments/testing, platform/reference memory, new account SUMMARY/FILES/LOGIC/HISTORY, ADR, README/setup/AGENTS, task records and `check_memory.py` module routing. No skills/global settings/ONBOARDING/docx changed.

## Executed checks

All commands ran at repository root. Dependency cache is inside ignored `.ai/generated/m2`; initial restricted downloads failed and succeeded with approved Maven network execution.

| Gate | Exact command/check | Result |
|---|---|---|
| Standard compile/unit/package/integration | `mvn -B -ntp '-Dmaven.repo.local=.ai/generated/m2' clean verify` | **Passed**: 6 unit + 18 integration = 24 tests, 0 failures/errors/skips; final standard JAR produced |
| Full reference regression | `mvn -B -ntp '-Dmaven.repo.local=.ai/generated/m2' -Preference clean verify` | **Passed**: 8 unit + 24 integration = 32 tests, 0 failures/errors/skips; account + existing reference coverage |
| Migration/schema | Flyway startup/validateWithResult + Hibernate validate in both suites; SQL duplicate/stale-write tests | **Passed on H2**; main V2 valid, optional reference V1 and V2 coexist |
| Actual session-CSRF integration | AccountFlowIT real CSRF endpoint/token exchange and session strategy | **Passed**: ID changes, old token rejected, new token accepted, no password hash retained in session principal |
| Live HTTP standard JAR | `& .ai/generated/account-http-smoke.ps1` | **Passed**, loopback 18081 with external test config/H2: health UP, anonymous profile 401, missing/old CSRF 403, registration 201, cookie ID rotation, saved Reading C1/Listening B2, logout 204 and profile 401, login TODAY/B2 |
| Live production-profile headers | `& .ai/generated/account-http-smoke.ps1 -Production` | **Passed**, loopback 18082 with test+prod/H2: health UP, Set-Cookie Secure/HttpOnly/Lax, API docs 404. This is a local test-profile check, not deployment/PostgreSQL verification |
| Artifact isolation | JDK 17 `jar.exe tf target/be-learning-english-0.0.1-SNAPSHOT.jar` | **Passed**: account controller, V2 and Security libraries included; no reference code/schema or H2 library |
| Documentation/baseline review | Python 3.11.9 `.ai/generated/review-account.py` and direct review of new feature code/security/migration | Source links and test-report totals checked; baseline modifications captured in ignored diff/change inventory; no baseline files removed. Git diff unavailable because no Git repository |
| Memory/scripts | Python 3.11.9: `.ai/scripts/repo_inventory.py`, `module_index.py`, `check_memory.py`, `task_summary.py`; `-m py_compile .ai/scripts/check_memory.py` | Reports generated, changed script compiles; memory heuristic shows no newer grouped source at check time |
| Real PostgreSQL | localhost:5432 probe, psql discovery; documented explicit TEST_DB_* suite command in TESTING.md | **Blocked / not run**: port unavailable, psql absent, no dedicated database credentials. Never substitute a production database |
| Full 30-minute idle timeout wait | No wall-clock wait performed | **Not run**; timeout configured, revoked/invalid session behavior and reauthentication destination tested |

The 32-test full suite includes standard account/application tests; these are not 56 distinct tests. Account-specific coverage is 6 unit + 16 integration. No test failures remain. Initial compilation used an unsupported CsrfConfigurer convenience method and a test syntax error; corrected before final successful runs. The first prod-header smoke assertion incorrectly inspected a cookie jar that discards Secure cookies over HTTP; corrected to inspect Set-Cookie attributes directly without exposing cookie values. All temporary Java processes were stopped in finally blocks.

## Review, limitations and handoff

Reviewed authentication allowlist, CSRF retention, principal ownership, hash/DTO/session privacy, normalization/uniqueness races, transaction boundaries, optimistic stale writes, enum/map validation, safe errors, migration isolation and OpenAPI/logout metadata. No unrelated business source was refactored. Existing reference runtime source/migration and input DOCX are unchanged. Workspace has no `.git`; no init/commit performed.

Runtime PostgreSQL compatibility still needs a dedicated test database. H2 is not proof of PostgreSQL SQL/dialect/concurrency behavior. V2 will apply on a configured local/dev/test startup; this task did not connect to production. In-memory sessions are lost on restart and are not shared across instances. Defaults (password 8–128, 30-minute idle timeout, same-origin integration) are implementation choices documented in PLAN/ADR/API because SRS did not prescribe them.

Client handoff: follow [API.md](API.md) for cookie/CSRF sequence, error codes, full replacement PUT, level inheritance, symbolic returnTo and optional Telegram navigation. Backend code is in [account](../../../src/main/java/com/learningenglish/account); standard runnable artifact is `target/be-learning-english-0.0.1-SNAPSHOT.jar` (requires PostgreSQL/DB_* for regular runtime).

Ignored local evidence: `.ai/generated/account-standard-build.log`, `account-reference-build.log`, `account-reference-reports/`, `account-test-summary.json`, `account-http-flow-result.json`, `account-http-prod-result.json`, `account-changes.diff`, `account-change-list.json`. Normal reports remain in `target/surefire-reports` and `target/failsafe-reports`.
