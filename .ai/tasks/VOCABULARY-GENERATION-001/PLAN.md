# VOCABULARY-GENERATION-001

Date: 2026-11-30. User requests generation of questions and lessons from the imported vocabulary through a separately callable function/tool or API.

## Scope and acceptance

1. Implement a reusable service and standalone CLI, following the vocabulary importer/TransactionTemplate pattern. No dependency or security-policy changes; existing routes only authorize LEARNER, so administrative publication is not exposed over HTTP in this task.
2. Add V10 for generation runs and source-context/question/lesson provenance. Keep V2–V9 unchanged. Generate SINGLE_CHOICE English→Vietnamese drafts by level/optional topic, bounded count and lesson size (1–50), with deterministic preview and explicit skip reasons. Reuse typed QuestionDefinition, QuestionCodec and QuestionGrader.
3. Filter structurally ambiguous/combined headwords/POS/meanings; select three distinct same-topic/level/POS distractors, excluding the same headword and obvious translation overlaps. Source DRAFT/license/CEFR remain review concerns; do not claim semantic validation from templates.
4. Separate preview (read-only), generate (approved=false, published=false), show, and publish (operator supplies exact reviewed content hash). Publication atomically creates new approved question revisions, changes only the generated lessons' current references and preserves all assigned versions/results. Verify draft graph against recorded plan before publishing.
5. Request UUID + normalized specification gives idempotent generation; changed parameters conflict. Serialize content generation/publication using the existing vocabulary-only guard, with no account/room/Telegram locks or external I/O. Preserve source snapshots and review hash/timestamps.
6. Provide PowerShell launcher and cross-platform Java commands. Reuse the importer environment/launcher logic instead of duplicating it. Keep default Spring app startup and Swagger unchanged.
7. Test deterministic selection, skips, bounded/grouped lessons, codec/grader behavior, replay/conflict, rollback, concurrent replay, tamper rejection, append-only publication and actual learning HTTP flow. Run standard/reference suites, rebuild standard JAR, and verify on the already authorized local learning_english DB via ignored .env. Create draft runs from eligible imported content; do not assert automatic pedagogical approval or publish unreviewed local content.
8. Update guide, affected module memory, latest schema-version checks and RESULT with exact evidence and limits. Preserve all pre-existing working-tree changes and raw files.
