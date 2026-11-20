# Learning catalog and lesson attempts

Verified 2026-11-19, REVIEW-MATCH-001; working tree, no task commit. Implements flow 02: catalog, pinned question versions, resumable/idempotent answers, seven interactions, feedback and results. QuestionBank now exposes content-only reviewed versions/variants/match questions and grading to review/match, without depending on their services.

Source: `src/main/java/com/learningenglish/learning`, [V3](../../../src/main/resources/db/migration/V3__create_learning_and_review_inbox.sql). Depends only on public account profile/owner-lock service, review MistakeSource/inbox service, shared generic validation/error handling and existing JPA/Jackson/Security. Private session LEARNER; POST CSRF; /me UUID derived from principal, not input.

Tests: QuestionGraderTest, QuestionCodecTest, LearningFlowIT, LearningAtomicityIT, LearningHttpIT and QuestionBankIT. Native Tomcat verifies browser cookies/CSRF. Current suite: 104 standard / 112 reference tests passed. [API](../../tasks/LEARNING-001/API.md), [traceability](../../tasks/LEARNING-001/REQUIREMENT.md), [current results](../../tasks/REVIEW-MATCH-001/RESULT.md), [FILES](FILES.md), [LOGIC](LOGIC.md), [HISTORY](HISTORY.md). No production curriculum auto-loaded; [offline examples](../../../examples/README.md). Real media/UI remain separate.
