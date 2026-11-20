# LEARNING-001 — SRS flow 02: choose area and practise lessons

Date: 2026-11-19. Source: SRS-Website-Hoc-Tieng-Anh.docx v1.1, FR-02.01–14, ALT-02.01–02, AC-02.01–06 and SYS-01–03. Task authorizes the required learning/review-inbox schema and feature APIs; existing session/CSRF policy and dependency versions remain unchanged. No production migration, frontend, media hosting/upload, admin/content authoring UI or full flow 03 scheduler.

## Acceptance / scope
- Paginated approved lesson catalog by five areas, topic and B1/B2/C1/C2; omitted level inherits account's per-area/default setting. Lesson objectives/examples and per-user not-started/in-progress/completed state. Empty filters return an empty page.
- Start with a client UUID request ID; explicit continue endpoint and current question index. Start and answer retries return their original attempt/result without duplicate rows. Different start IDs intentionally create distinct practice attempts; catalog status/continue use the newest attempt.
- Pin approved immutable question-version IDs in each attempt. Never send grading rules, accepted answers, explanations or Listening transcript before a valid submission for that question. Previously answered questions retain exact payload/result.
- Seven interaction types cover all SRS exercises: WORD_ASSEMBLY, SINGLE_CHOICE (meaning/phoneme/stress/heading/listening), TEXT_INPUT (fill/rewrite), SENTENCE_ORDER, ERROR_CORRECTION, READING_EVIDENCE, SELF_RECORDING. Grade only reviewed answer keys/variants, never generative grading.
- Enforce complete/valid payloads and question order. Word/tile tasks use stable unique tile IDs; sentence orders match reviewed permutations. Error correction checks segment + replacement; Reading checks option + evidence separately. Text normalization is explicit in content rules.
- Persist answer, feedback, explanation/example and post-submit transcript atomically; wrong graded answers upsert one per-account/knowledge review inbox item. Read-only review inbox is the minimum flow 02 integration; review sessions/rescheduling belong to flow 03.
- Self recording stays in the browser; server accepts COMPLETED/SKIPPED only and excludes it from scored denominator. Loading media/denied mic/draft editing do not create wrong answers; Angular handles media retry and local recording.
- Completed results separate correct/graded totals, mistakes and ungraded activities. Results/attempts/responses are owner-only; mutations retain CSRF. New accounts must select a level first.

## Design / defaults
- Reuse account enums, public profile contract and a targeted transactional profile-lock service method; no learning code accesses AccountRepository. Serialize learner writes via owner-row lock, then attempt lock. This protects start/answer idempotency and review upserts without new infrastructure.
- Entities: published lesson metadata + ordered version IDs; approved immutable question version with private JSON definition; attempt with frozen version IDs; submission with immutable serialized result snapshot; minimal review item with unique owner+knowledge key.
- Main V3 migration; existing V1/V2 stay immutable. Java/Maven/Boot/dependencies unchanged. JSON uses existing Jackson; SQL/Hibernate remain PostgreSQL-compatible and tested on H2, with real PostgreSQL gate if environment exists.
- Catalog serves published metadata; starting a lesson requires approved matching questions. No invented approved production curriculum. Supply representative SRS-based fixtures and reviewed-content SQL format/examples for local/test import, never auto-seed demonstration content into production.
- Bounded inputs/pages/lesson size, correct enum sets, stable symbolic IDs and safe ProblemDetail errors. No real secrets or personal data in source/logs/docs.

## Work / checks
1. Save baseline; implement domain/schema, grading/validation, catalog/attempt APIs, review inbox and narrow account locking contract.
2. Add unit tests for all interactions and invalid payloads; real MVC/security/JPA plus Tomcat HTTP tests for six ACs, privacy, ownership/CSRF/onboarding, retry conflicts, concurrent duplicates, resume, content revisions and rollback boundaries.
3. Run standard and reference clean verify, inspect JAR/migrations, perform live HTTP smoke where feasible. Record PostgreSQL limitations and exact checks.
4. Review baseline diff/new files; update learning/review and affected account/platform/reference memory, API/database/security/setup docs, task API/RESULT and scripts' module routing.

Workspace has no Git. Use saved baseline and explicit changed-file review; never claim git diff or PostgreSQL execution without evidence.
