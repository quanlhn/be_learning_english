# Learning files — verified 2026-11-19

Java source below: `src/main/java/com/learningenglish/learning/`.

| Files | Responsibility | Tests |
|---|---|---|
| QuestionBank, QuestionVersionRepository | Approved batched content/variants/grading; newQuestions excludes studied web/reserved Telegram knowledge; availableVariant enables safe skip without rollback-only | QuestionBankIT, ReviewFlowIT, MatchFlowIT, TelegramFlowIT |
| QuestionDefinition | Optional reviewed hint, original constructor/JSON remain compatible | QuestionCodecTest, ReviewFlowIT |
| LearningController, LearningDtos | Catalog, lesson, start/continue/current/history/submit/result API and explicit safe DTOs | LearningFlowIT |
| LearningService | Transactions, profile fallback/locks, pinned assignments, ownership/order/idempotency, atomic review call | Flow + atomicity tests |
| QuestionDefinition, QuestionCodec | Trusted private content format, fail-closed content checks, prompt/feedback separation and immutable result serialization | QuestionCodecTest, transcript/revision tests |
| QuestionGrader, QuestionType, ActivityStatus | Complete payload validation and deterministic seven-type grading | QuestionGraderTest + six AC tests |
| LearningLesson, QuestionVersion | Published metadata and immutable reviewed content revisions | SQL fixture/import/revision tests |
| LearningContentAuthoringService | Public trusted authoring boundary: existing write transaction required; codec/grader checks; draft graph verification and append-only approved revisions; vocabulary never accesses learning persistence directly | LearningContentAuthoringServiceTest, VocabularyLessonGenerationIT, VocabularyGeneratedLearningIT |
| LearningAttempt, AttemptStatus, LearningSubmission | Frozen version list, position/status and original result JSON | Retry/resume/concurrency tests |
| *Repository | Catalog/topic/progress batch lookup, owner-scoped requests/submissions and attempt locks | Real JPA/Flyway suite |
| LearningProblem, LearningExceptionHandler | Safe domain error codes/field messages | Negative flow tests |
| `src/main/resources/db/migration/V3__create_learning_and_review_inbox.sql` | Learning/review schema, FKs/checks/uniqueness/indexes | Flyway/Hibernate validation |
| `src/test/java/com/learningenglish/learning/*` | Fixtures, grader/codec unit tests, MVC flow and concurrency/rollback integration | [RESULT](../../tasks/LEARNING-001/RESULT.md) |
| `examples/learning-content.sql`, `examples/README.md` | Explicit offline local/test content, never classpath/autoloaded | Import/usable lesson integration test |

Narrow account changes: AccountRepository lock query + AccountService.lockProfileForLearningWrite. Review module owns its own records/API and is documented separately.
