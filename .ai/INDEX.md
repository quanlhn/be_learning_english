# AI Project Index

Verified: 2026-11-19, ACCOUNT-001. SRS flow 01 implemented; no Git repository/commit.

## Navigation
- `PROJECT_OVERVIEW.md`: runtime, build, deployment profile summary
- `ARCHITECTURE.md`: module/package topology and interaction
- `CONVENTIONS.md`: coding and test patterns derived from code
- `SECURITY.md`: authentication/authorization and secret-handling boundaries
- `DATABASE.md`: persistence, migrations, transactions
- `API_INDEX.md`: REST endpoints and contracts
- `patterns/`: canonical example paths (do not paste full code)
- `modules/<domain>/SUMMARY.md`: module entry point; FILES/LOGIC/HISTORY for detail
- `tasks/<TASK-ID>/`: task requirement, plan, results
- `decisions/`: architecture decision records

## Modules
| Module | Source root | Memory | Verified at | Commit |
|---|---|---|---|---|
| platform | `src/main/java/com/learningenglish`, `src/main/resources` | [SUMMARY](modules/platform/SUMMARY.md) | 2026-11-19 | No Git repository |
| account | `src/main/java/com/learningenglish/account` | [SUMMARY](modules/account/SUMMARY.md) | 2026-11-19 | No Git repository |
| reference (opt-in technical example) | `src/reference`, `src/reference-test` | [SUMMARY](modules/reference/SUMMARY.md) | 2026-11-19 | No Git repository |

## Build and task entry points
- [Setup in Vietnamese](../README-CODEX-SETUP.md), [testing](TESTING.md), [dependencies](DEPENDENCIES.md), [environments](ENVIRONMENTS.md).
- [Bootstrap decision](decisions/0001-bootstrap.md), [INIT-001 plan](tasks/INIT-001/PLAN.md), [result](tasks/INIT-001/RESULT.md).
- Account: [API](tasks/ACCOUNT-001/API.md), [requirements](tasks/ACCOUNT-001/REQUIREMENT.md), [PLAN](tasks/ACCOUNT-001/PLAN.md), [RESULT](tasks/ACCOUNT-001/RESULT.md), [ADR](decisions/0002-account-session-and-levels.md).
- Start with a module SUMMARY, then open only relevant FILES/LOGIC/patterns and source. Source and executed tests override documentation.

## Rule
Read this index and relevant module summary first. Do not read every markdown file by default.
