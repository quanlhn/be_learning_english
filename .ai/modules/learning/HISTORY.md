# Learning history

## 2026-11-30 | VOCABULARY-GENERATION-001
- Added public LearningContentAuthoringService for trusted cross-feature draft creation/verification and append-only approved publication inside a caller-owned write transaction. Vocabulary owns guard/run/provenance and calls this contract; existing learner API/lock order stays unchanged.
- Final `mvn clean verify`: 172 passed; `mvn -Preference clean verify`: 180 passed, no failure/error/skip. Generated lessons tested through existing catalog/start/submit HTTP and pinned answers after later publication; authoring rejects calls without a write transaction.
- Actual local DB now has 2,355 unapproved questions in 252 unpublished lessons, all linked to three generation runs. Local publication awaits content review; the publish service/CLI is implemented and integration-tested. [Guide](../../../docs/VOCABULARY-GENERATION.md), [RESULT](../../tasks/VOCABULARY-GENERATION-001/RESULT.md). No agent commit.

## 2026-11-30 | VOCABULARY-DATA-001
- Added [Vietnamese vocabulary data guide](../../../docs/VOCABULARY-DATA.md): dictionary sources/translation, source-backed schema limits, local/test SQL import, API checks and version/provenance rules. Runtime/schema unchanged.
- `mvn '-Dtest=QuestionCodecTest' '-Dit.test=LearningFlowIT' clean verify` passed: 19 tests, zero failures/errors/skips, H2 PostgreSQL mode. Existing SQL sample imported and both lessons usable in integration tests. Wrapper bootstrap failed; direct Maven succeeded with approved network access. No real PostgreSQL/import/crawl/translation service execution. [RESULT](../../tasks/VOCABULARY-DATA-001/RESULT.md).

## 2026-11-27 | ACCESS-TOKEN-001
- Controller documentation now requires Bearer tokens. Native HTTP tests carry tokens returned by registration/login; lesson/grading/progress/ownership and owner-lock rules unchanged.
- Full standard 136 / reference 144 tests passed (zero failure/error/skip); real PostgreSQL and production migration not run. [RESULT](../../tasks/ACCESS-TOKEN-001/RESULT.md). No commit.

## 2026-11-20 | TELEGRAM-001
- New-content selection and safe optional variant contract; no Telegram dependency in content bank. Real selector test checks studied/reserved/duplicate-knowledge exclusion.
- Explicit DTO schema names; existing lesson behavior unchanged. Full 132 standard / 140 reference passed. [RESULT](../../tasks/TELEGRAM-001/RESULT.md).

## 2026-11-19 | REVIEW-MATCH-001
- Added content-only QuestionBank, paged approved content queries and optional reviewed hints. Existing lesson APIs and constructor/JSON compatibility retained.
- Web mistakes now pass source and original answer/feedback for append-only history. Review/match advice reuses existing safe learning errors.
- QuestionBankIT and cross-flow integration tests passed; full suite 104 standard / 112 reference. [RESULT](../../tasks/REVIEW-MATCH-001/RESULT.md).

## 2026-11-19 | LEARNING-001
- Implemented all flow 02 backend interactions, catalog/progress/continue/results and minimal review-inbox integration.
- Main V3, immutable reviewed versions/snapshots, owner-scoped CSRF endpoints and consistent owner -> attempt lock order. Existing dependency versions/V1/V2 unchanged.
- Passed 69 standard tests (30 unit + 39 integration), 77 including reference (32 + 45); includes native HTTP/Tomcat, all six ACs, concurrent duplicate/upsert and rollback tests. [RESULT](../../tasks/LEARNING-001/RESULT.md).
- PostgreSQL localhost:5432 unavailable/no TEST_DB_URL; no production migration, Git commit, UI, real media hosting or full flow 03 scheduler.

