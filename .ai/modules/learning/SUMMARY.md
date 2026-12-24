# Learning catalog and lesson attempts

2026-12-24 VOCABULARY-DICTIONARY-004: vocabulary lessons have a kind (WORD/IDIOM/COLLOCATION), a parent topic and a group; two endpoints browse them. MATCHING: prompt.tiles are words, prompt.options meanings, answer.tileIds lists option ids in tile order; web only. QuestionBank picks ids before reading content. [RESULT](../../tasks/VOCABULARY-DICTIONARY-004/RESULT.md).

2026-12-23 LEARNING-MODULE-002: LearningGuideService serves topics, recommendations, theory and sources; LessonNoteService keeps one private note per learner and lesson. Sentence-order grading compares tile text, so identical tiles are interchangeable. [RESULT](../../tasks/LEARNING-MODULE-002/RESULT.md).

2026-12-23 UI-OVERHAUL-001: `GET /api/learning/overview` returns published lesson counts and completed counts per area and level; `GET /api/learning/attempts` lists the caller's own attempts. [RESULT](../../tasks/UI-OVERHAUL-001/RESULT.md).

2026-12-01 ADMIN-AUTHORING-001: Learning-owned AdminContentPublisher appends approved versions and publishes assembled lessons. Newly authored admin questions remain learner_visible=false until lesson publication; QuestionBank respects that lifecycle while legacy/CLI content keeps previous visibility. Choice options are shuffled at publication without changing IDs or keys. [Guide](../../../docs/ADMIN-AUTHORING.md), [module](../admin-authoring/SUMMARY.md).

2026-12-01 SHADOWING-001: reviewed shadowing lessons use SELF_RECORDING with immutable audio/segment versions. `ShadowingContentAuthoringService` owns publication writes; the shadowing module reads public question ownership/version checks. Existing completion/skipping stays unscored. [Guide](../../../docs/SHADOWING.md), [module](../shadowing/SUMMARY.md).

2026-11-30 VOCABULARY-GENERATION-001: public LearningContentAuthoringService validates authored drafts with existing codec/grader, requires a caller-owned write transaction and appends approved revisions during reviewed publication. Vocabulary calls this boundary instead of learning repositories/SQL. Existing learner API, owner-lock order, prompt privacy and pinned attempts/results remain compatible. [Guide](../../../docs/VOCABULARY-GENERATION.md), [RESULT](../../tasks/VOCABULARY-GENERATION-001/RESULT.md).

2026-11-30 VOCABULARY-IMPORT-001: separate [vocabulary module](../vocabulary/SUMMARY.md) now owns the V9 catalog and CSV import; it does not publish/change learning questions. [Guide and question-generation proposal](../../../docs/VOCABULARY-IMPORT.md). Learning DTO/codec/grading/version behavior unchanged.

Earlier 2026-11-30 survey: [Vietnamese vocabulary data guide](../../../docs/VOCABULARY-DATA.md) maps V3/QuestionDefinition to manual question import and dictionary/translation sources. Its prior “no dictionary schema” finding is superseded by V9. [Survey results](../../tasks/VOCABULARY-DATA-001/RESULT.md).

Verified 2026-11-27 ACCESS-TOKEN-001: private APIs now use Bearer access tokens; cookie/CSRF login replaced, no refresh token. Webhook Telegram keeps its server secret. Existing ownership/domain rules unchanged. [Current client guide](../../../docs/AUTHENTICATION.md), [RESULT](../../tasks/ACCESS-TOKEN-001/RESULT.md). Older notes below describe previous auth contracts.

OpenAPI contract source: [LearningDtos](../../../src/main/java/com/learningenglish/learning/LearningDtos.java) uses unique Learning* schema names; JSON field/constructor/runtime contracts stay compatible. Consolidated examples are checked against these source schemas.

Verified 2026-11-20 TELEGRAM-001: QuestionBank adds newQuestions (exclude answered web/reserved Telegram knowledge, unique knowledge) and availableVariant (unavailable content can be skipped without a rollback-only transaction). Telegram uses content-only contracts; no Telegram service dependency. DTO schema names disambiguated for Swagger; runtime lesson contracts unchanged. Real selection and full regressions: [RESULT](../../tasks/TELEGRAM-001/RESULT.md).

Verified 2026-11-19, REVIEW-MATCH-001; working tree, no task commit. Implements flow 02: catalog, pinned question versions, resumable/idempotent answers, seven interactions, feedback and results. QuestionBank now exposes content-only reviewed versions/variants/match questions and grading to review/match, without depending on their services.

Source: `src/main/java/com/learningenglish/learning`, [V3](../../../src/main/resources/db/migration/V3__create_learning_and_review_inbox.sql). Depends only on public account profile/owner-lock service, review MistakeSource/inbox service, shared generic validation/error handling and existing JPA/Jackson/Security. Private session LEARNER; POST CSRF; /me UUID derived from principal, not input.

Tests: QuestionGraderTest, QuestionCodecTest, LearningFlowIT, LearningAtomicityIT, LearningHttpIT and QuestionBankIT. Native Tomcat verifies browser cookies/CSRF. Current suite: 104 standard / 112 reference tests passed. [API](../../tasks/LEARNING-001/API.md), [traceability](../../tasks/LEARNING-001/REQUIREMENT.md), [current results](../../tasks/REVIEW-MATCH-001/RESULT.md), [FILES](FILES.md), [LOGIC](LOGIC.md), [HISTORY](HISTORY.md). No production curriculum auto-loaded; [offline examples](../../../examples/README.md). Real media/UI remain separate.
