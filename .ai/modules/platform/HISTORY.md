# Platform history

## 2026-11-20 | TELEGRAM-001
- Optional disabled Telegram env wiring; current main schema V7. Browser security/framework unchanged.
- Consolidated OpenAPI examples/export and unique module DTO schema names, all-route contract test. Full 132 standard / 140 reference passed. [RESULT](../../tasks/TELEGRAM-001/RESULT.md).

## 2026-11-19 | REVIEW-MATCH-001
- Shared UTC Clock/scheduling and safe JSON snapshots support review deadlines/replays and match completion. No dependency, auth policy or YAML change.
- Standard JAR includes V4/V5/V6 and excludes reference/H2/test content; startup smoke passed. Full suite 104 standard / 112 reference. [RESULT](../../tasks/REVIEW-MATCH-001/RESULT.md).

## 2026-11-19 | LEARNING-001
- Main V3 adds learning and minimum review-inbox schema; existing security/config/framework versions stay unchanged.
- New private business APIs reuse session/CSRF and shared validation/missing-resource errors. [Tests](../../tasks/LEARNING-001/RESULT.md).

## 2026-11-19 | ACCOUNT-001
- Account module now supplies session/CSRF auth. Platform config adds cookie/idle policy and logging privacy; smoke test authenticates when checking demo absence.
- Main V2 adds account/preferences schema. No production migration or Git commit. [Results](../../tasks/ACCOUNT-001/RESULT.md).

## 2026-11-19 | INIT-001
- Created Java 17/Maven/Boot foundation, environments, safe central errors, health and OpenAPI.
- Normal build excludes reference code and H2. Added default integration smoke coverage and completed AI workspace.
- Initial reference test exposed Boot advice precedence; fixed with explicit highest-priority advice.
- Commands/results and limitations: [INIT-001 RESULT](../../tasks/INIT-001/RESULT.md). No Git repository/commit.
