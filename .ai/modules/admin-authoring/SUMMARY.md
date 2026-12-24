# Admin accounts and authoring — 2026-12-01

2026-12-23 LEARNING-MODULE-002: BulkReviewService approves or publishes up to 100 items per call, each in its own transaction with its own result. LessonPackImportCommand imports a file pack as published lessons and records its sources. [Pack guide](../../../data/lesson-pack-v1/README.md), [RESULT](../../tasks/LEARNING-MODULE-002/RESULT.md).

2026-12-03 v2: mixed-lesson tool now samples 15–20 distinct questions per lesson, permits reuse across lessons and balances usage. Format-2 plans/default c1-mix-v2 isolate new settings from existing format-1 published lessons. Actual local preview: 75 lessons/1,329 assignments, no new publication. [Result](../../tasks/C1-MIXED-LESSONS-V2/RESULT.md).

2026-12-03 operator tooling: `scripts/generate_c1_lessons.py` uses existing approval/lesson APIs, deterministic balanced topic-aware grouping, immutable plans and content-validated transfer between DBs. Windows actual run approved 400 C1 and published 75 lessons (15/skill); replay verified 75 total. No API/schema change. [Guide](../../../docs/C1-MIXED-LESSONS.md), [result](../../tasks/C1-MIXED-LESSONS/RESULT.md).

ADMIN-AUTHORING-001 adds role-protected content workflows for all five skills and 15 templates. V12 persists account_role and a serialized first-admin guard. Public registration remains LEARNER; optional first-admin bootstrap needs a separate >=32-character secret (default disabled), then admin-only account creation. JWT accepts LEARNER or ADMIN+LEARNER snapshots; AccessTokenFilter obtains current DB roles for authorization. No default admin/account promotion endpoint.

V13 owns authoring families/drafts/events/media metadata/lesson drafts and adds learner_visible to immutable question versions. Drafts may be incomplete; submit/approve validate full codec, grading, media and per-skill rules. Owner locks precede draft/family writes; versions prevent stale updates; approval appends immutable Learning-owned versions. Content becomes learner-visible only on lesson publication. Existing CLI/legacy content defaults visible and is not automatically imported or approved.

Sources: `account/AdminAccount*`, `authoring/*`, `learning/AdminContentPublisher`, `vocabulary/VocabularyLookupService`, `shadowing/ShadowingMediaAuthoringService`. Vocabulary lookup supports escaped literal wildcard search and deterministic same-POS alternative suggestions. Shared model audio uses PostgreSQL bytea, admin-only before publication, authenticated learner media afterwards. QuestionBank excludes unpublished authored versions; Telegram skips private audio it cannot fetch instead of sending broken questions.

Verification: full standard suite 193 tests (77 unit + 116 integration), zero failures/errors/skips; focused reference/OpenAPI/JWT checks passed. H2 PostgreSQL mode only, no live DB/bootstrap/deployment. [Guide](../../../docs/ADMIN-AUTHORING.md), [task](../../tasks/ADMIN-AUTHORING-001/RESULT.md).
