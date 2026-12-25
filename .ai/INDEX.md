# AI Project Index

2026-12-25 SPEAKING-006: V19, module `listening`, shadowing library, speech consent. [Result](tasks/SPEAKING-006/RESULT.md).

2026-12-03 TELEGRAM-UBUNTU-DOCS: Telegram guide now targets native Ubuntu systemd + existing cloudflared tunnel, api.quanlhn.com webhook, persisted app.env and safe Bot API admin helper. Covers routing/Access checks, FE linking/schedule, private-audio limitation and web lesson vs bot question counts. Embedded Bash/Python/JSON and local links validated; no live bot/VM configuration performed. [Guide](../docs/TELEGRAM-SETUP.md), [result](tasks/TELEGRAM-UBUNTU-DOCS/RESULT.md).

2026-12-03 C1-MIXED-LESSONS-V2: revised operator sampling to 15–20 unique questions/lesson, reuse across lessons with balanced source frequency. Default run c1-mix-v2, format-2 plans pin size/reuse settings; legacy format-1 plans remain resumable. Sixteen tests passed; actual Windows preview produced 75 planned lessons/1,329 assignments from 400 approved C1 sources. No new lessons published in this tool revision. Separate v2 Ubuntu bundle prepared. [Guide](../docs/C1-MIXED-LESSONS.md), [result](tasks/C1-MIXED-LESSONS-V2/RESULT.md).

2026-12-03 C1-MIXED-LESSONS: seed-based operator tool partitions approved C1 pack questions into 15 balanced lessons/skill and publishes through existing admin APIs. User authorized approving the 400 C1 source drafts on Windows; actual PostgreSQL now has 75 published C1 lessons, 400 approved C1, 400 B2 still draft. Live replay verified no duplicates. Portable source-plan transfer validates question content while remapping VM-local version IDs. Ubuntu remains user-run password SSH. [Guide](../docs/C1-MIXED-LESSONS.md), [result](tasks/C1-MIXED-LESSONS/RESULT.md).

2026-12-02 QUESTION-PACK-800: authored 800 B2/C1 questions (80 per skill/level), CSV/JSON, 180 synthetic audio assets, transactional SQL/Ubuntu package. Backend pack validation passed; local PostgreSQL backed up and migrated V10→V13. User explicitly approved first Windows admin creation; bootstrap succeeded, 800 DRAFT + 180 audio imported and replay verified without duplication. Ubuntu transfer remains user-run via password SSH; no VM import claimed. [Pack](../data/question-pack-b2-c1-800/README.md), [result](tasks/QUESTION-PACK-800/RESULT.md).

2026-12-01 ADMIN-AUTHORING-001: V12/V13 add persisted ADMIN/LEARNER roles, guarded first-admin API, admin account creation, 15 guided question templates, drafts/review/audit, audio and lesson publishing. Standard 193 tests passed. Previous shadowing work preserved; no live migration, bootstrap or deployment. [Module](modules/admin-authoring/SUMMARY.md), [guide](../docs/ADMIN-AUTHORING.md), [result](tasks/ADMIN-AUTHORING-001/RESULT.md).

2026-12-01 SHADOWING-001: V11 adds segmented shadowing, private recordings in PostgreSQL bytea, retention/delete and optional durable Azure pronunciation assessment. Standard full suite 185 tests passed. No production migration/publication or live Azure evaluation performed. [Module](modules/shadowing/SUMMARY.md), [guide](../docs/SHADOWING.md), [result](tasks/SHADOWING-001/RESULT.md).

2026-11-30 VOCABULARY-GENERATION-001: V10 adds operator generation runs/provenance; reusable service + CLI preview/generate/show/hash-reviewed publication. Learning owns authoring persistence through a public service. Standard 172 / reference 180 tests passed. Actual local PostgreSQL V9→V10 created 2,355 draft questions / 252 draft lessons across B1/B2/C1; no automatic publication. [Guide](../docs/VOCABULARY-GENERATION.md), [runs](tasks/VOCABULARY-GENERATION-001/GENERATED-RUNS.json), [RESULT](tasks/VOCABULARY-GENERATION-001/RESULT.md). Older counts below are historical.

2026-11-30 VOCABULARY-IMPORT-001: additive V9 introduces a separate vocabulary catalog and operator-only CSV import. Standard 158 / reference 166 tests passed; actual PostgreSQL local `learning_english` V8→V9/import/replay verified (2,721 entries, 2,943 DRAFT senses). [Module](modules/vocabulary/SUMMARY.md), [guide/proposal](../docs/VOCABULARY-IMPORT.md), [RESULT](tasks/VOCABULARY-IMPORT-001/RESULT.md). Existing question flows/auth unchanged; older verification notes below are historical.

2026-11-27 JWT-ACCESS-001 supersedes opaque tokens: HS256 JWT carries account UUID/email/roles and standard lifetime/issuer/audience/jti claims. JWT_SECRET (Base64, at least 32 random bytes) required. V8 hash registry still enforces expiry/owner/revocation; no new migration or dependency. [Guide](../docs/AUTHENTICATION.md), [RESULT](tasks/JWT-ACCESS-001/RESULT.md). Earlier dated auth notes are historical.

2026-11-27 ACCESS-TOKEN-001: register/login return expiring opaque Bearer tokens; private APIs no longer use session/CSRF, no refresh token. Additive V8 stores token hashes/expiry/revocation, V1–V7 unchanged. [Guide](../docs/AUTHENTICATION.md), [RESULT](tasks/ACCESS-TOKEN-001/RESULT.md). Prior dated notes are historical.

Verified: 2026-11-27, JWT-ACCESS-001. Standard 145 / reference 153 tests passed; PostgreSQL real-server verification not run. Backend SRS flows 01–05 implemented; Telegram optional/default disabled. Existing operator documentation edits were preserved; no task commit. Consolidated [Swagger](../docs/swagger.json) and [Telegram guide](../docs/TELEGRAM-SETUP.md).

## Navigation
- [Operator/source guide](../docs/README.md): local startup, server/systemd/Cloudflare, static Swagger UI and publishing.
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
| platform | `src/main/java/com/learningenglish`, `src/main/resources` | [SUMMARY](modules/platform/SUMMARY.md) | 2026-11-27 | Working tree |
| account | `src/main/java/com/learningenglish/account` | [SUMMARY](modules/account/SUMMARY.md) | 2026-11-27 | Working tree |
| learning | `src/main/java/com/learningenglish/learning` | [SUMMARY](modules/learning/SUMMARY.md) | 2026-11-27 | Working tree |
| vocabulary catalog/import | `src/main/java/com/learningenglish/vocabulary` | [SUMMARY](modules/vocabulary/SUMMARY.md) | 2026-11-30 | Working tree |
| review sessions/schedule/history | `src/main/java/com/learningenglish/review` | [SUMMARY](modules/review/SUMMARY.md) | 2026-11-27 | Working tree |
| quick matches | `src/main/java/com/learningenglish/match` | [SUMMARY](modules/match/SUMMARY.md) | 2026-11-27 | Working tree |
| Telegram | `src/main/java/com/learningenglish/telegram` | [SUMMARY](modules/telegram/SUMMARY.md) | 2026-11-27 | Working tree |
| reference (opt-in technical example) | `src/reference`, `src/reference-test` | [SUMMARY](modules/reference/SUMMARY.md) | 2026-11-27 | Working tree |

## Build and task entry points
- Documentation 2026-11-27: [DOCS-RUN-DEPLOY-001 plan](tasks/DOCS-RUN-DEPLOY-001/PLAN.md), [result](tasks/DOCS-RUN-DEPLOY-001/RESULT.md). No backend/config/schema change.
- Flow 05 + consolidated Swagger: [API](tasks/TELEGRAM-001/API.md), [PLAN](tasks/TELEGRAM-001/PLAN.md), [RESULT](tasks/TELEGRAM-001/RESULT.md), [ADR](decisions/0005-telegram-webhook-deliveries-and-openapi.md).
- [Setup in Vietnamese](../README-CODEX-SETUP.md), [testing](TESTING.md), [dependencies](DEPENDENCIES.md), [environments](ENVIRONMENTS.md).
- [Bootstrap decision](decisions/0001-bootstrap.md), [INIT-001 plan](tasks/INIT-001/PLAN.md), [result](tasks/INIT-001/RESULT.md).
- Account: [API](tasks/ACCOUNT-001/API.md), [requirements](tasks/ACCOUNT-001/REQUIREMENT.md), [PLAN](tasks/ACCOUNT-001/PLAN.md), [RESULT](tasks/ACCOUNT-001/RESULT.md), [ADR](decisions/0002-account-session-and-levels.md).
- Start with a module SUMMARY, then open only relevant FILES/LOGIC/patterns and source. Source and executed tests override documentation.
- Flows 03/04: [API](tasks/REVIEW-MATCH-001/API.md), [requirements](tasks/REVIEW-MATCH-001/REQUIREMENT.md), [PLAN](tasks/REVIEW-MATCH-001/PLAN.md), [RESULT](tasks/REVIEW-MATCH-001/RESULT.md), [ADR](decisions/0004-review-schedule-and-quick-matches.md).
- Learning: [API](tasks/LEARNING-001/API.md), [requirements](tasks/LEARNING-001/REQUIREMENT.md), [PLAN](tasks/LEARNING-001/PLAN.md), [RESULT](tasks/LEARNING-001/RESULT.md), [ADR](decisions/0003-learning-attempts-and-reviewed-grading.md), [offline examples](../examples/README.md).

## Rule
Read this index and relevant module summary first. Do not read every markdown file by default.
