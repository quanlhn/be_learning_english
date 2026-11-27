# Platform history

## 2026-11-27 | JWT-ACCESS-001
- Updated source-generated Swagger JWT scheme/schema/user-claim descriptions and fictional three-part JWT examples. Added JWT_SECRET to local/server/env guides; standard artifact excludes reference/H2/test signing key.
- Standard 145 / reference 153 tests passed; zero failure/error/skip. PostgreSQL real-server and production deployment not run. [RESULT](../../tasks/JWT-ACCESS-001/RESULT.md). No commit.

## 2026-11-27 | ACCESS-TOKEN-001
- Configured stateless header-only authentication and removed session cookie configuration. Exported all 45 OpenAPI operations with Vietnamese purpose/usage/error descriptions, Bearer security and request/response examples. Standard JAR contains V8/token filter and excludes reference/H2; dependencies and V1–V7 unchanged.
- Full standard 136 / reference 144 tests passed (zero failure/error/skip); real PostgreSQL and production migration not run. [RESULT](../../tasks/ACCESS-TOKEN-001/RESULT.md). No commit.

## 2026-11-27 | DOCS-RUN-DEPLOY-001
- Added operator docs for local/PostgreSQL, Ubuntu/systemd + Cloudflare Tunnel, and static Swagger/Pages; docs/index.html is a read-only Swagger UI 5.34.0 viewer.
- Passed 104 local links/7 Markdown files, inline JS syntax, local HTTP HTML/JSON smoke and CDN HEAD checks. Backend/POM/config/schema/security/canonical spec unchanged; Maven/browser/server/cloud deployment not run. [RESULT](../../tasks/DOCS-RUN-DEPLOY-001/RESULT.md).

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
