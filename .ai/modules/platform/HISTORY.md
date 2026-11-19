# Platform history

## 2026-11-19 | ACCOUNT-001
- Account module now supplies session/CSRF auth. Platform config adds cookie/idle policy and logging privacy; smoke test authenticates when checking demo absence.
- Main V2 adds account/preferences schema. No production migration or Git commit. [Results](../../tasks/ACCOUNT-001/RESULT.md).

## 2026-11-19 | INIT-001
- Created Java 17/Maven/Boot foundation, environments, safe central errors, health and OpenAPI.
- Normal build excludes reference code and H2. Added default integration smoke coverage and completed AI workspace.
- Initial reference test exposed Boot advice precedence; fixed with explicit highest-priority advice.
- Commands/results and limitations: [INIT-001 RESULT](../../tasks/INIT-001/RESULT.md). No Git repository/commit.
