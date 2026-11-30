# Learning catalog and lesson attempts

2026-11-30 documentation: [Vietnamese vocabulary data guide](../../../docs/VOCABULARY-DATA.md) maps V3/QuestionDefinition to manual local/test import, dictionary sources, translation, provenance and immutable publication rules. No dedicated dictionary schema or automatic importer exists; future model is a proposal only. [Task results](../../tasks/VOCABULARY-DATA-001/RESULT.md).

Verified 2026-11-27 ACCESS-TOKEN-001: private APIs now use Bearer access tokens; cookie/CSRF login replaced, no refresh token. Webhook Telegram keeps its server secret. Existing ownership/domain rules unchanged. [Current client guide](../../../docs/AUTHENTICATION.md), [RESULT](../../tasks/ACCESS-TOKEN-001/RESULT.md). Older notes below describe previous auth contracts.

OpenAPI contract source: [LearningDtos](../../../src/main/java/com/learningenglish/learning/LearningDtos.java) uses unique Learning* schema names; JSON field/constructor/runtime contracts stay compatible. Consolidated examples are checked against these source schemas.

Verified 2026-11-20 TELEGRAM-001: QuestionBank adds newQuestions (exclude answered web/reserved Telegram knowledge, unique knowledge) and availableVariant (unavailable content can be skipped without a rollback-only transaction). Telegram uses content-only contracts; no Telegram service dependency. DTO schema names disambiguated for Swagger; runtime lesson contracts unchanged. Real selection and full regressions: [RESULT](../../tasks/TELEGRAM-001/RESULT.md).

Verified 2026-11-19, REVIEW-MATCH-001; working tree, no task commit. Implements flow 02: catalog, pinned question versions, resumable/idempotent answers, seven interactions, feedback and results. QuestionBank now exposes content-only reviewed versions/variants/match questions and grading to review/match, without depending on their services.

Source: `src/main/java/com/learningenglish/learning`, [V3](../../../src/main/resources/db/migration/V3__create_learning_and_review_inbox.sql). Depends only on public account profile/owner-lock service, review MistakeSource/inbox service, shared generic validation/error handling and existing JPA/Jackson/Security. Private session LEARNER; POST CSRF; /me UUID derived from principal, not input.

Tests: QuestionGraderTest, QuestionCodecTest, LearningFlowIT, LearningAtomicityIT, LearningHttpIT and QuestionBankIT. Native Tomcat verifies browser cookies/CSRF. Current suite: 104 standard / 112 reference tests passed. [API](../../tasks/LEARNING-001/API.md), [traceability](../../tasks/LEARNING-001/REQUIREMENT.md), [current results](../../tasks/REVIEW-MATCH-001/RESULT.md), [FILES](FILES.md), [LOGIC](LOGIC.md), [HISTORY](HISTORY.md). No production curriculum auto-loaded; [offline examples](../../../examples/README.md). Real media/UI remain separate.
