# LEARNING-001 — SRS flow 02 result

Verified 2026-11-19. Backend flow 02 implemented and tested. [Requirements](REQUIREMENT.md), [plan](PLAN.md), [API/client guide](API.md), [decision](../../decisions/0003-learning-attempts-and-reviewed-grading.md). Real PostgreSQL execution remains unavailable; no production migration/deployment performed.

## Delivered behavior

- Published lesson catalog with area/effective or explicit level/topic/page filters, objectives/examples and latest per-owner progress. Empty results supported; page size/offset inputs bounded.
- Version-pinned practice attempts, idempotent start request, per-lesson and global Today continue endpoints, current/previous question access, exact saved answers, and completed results.
- Seven deterministic interactions cover all SRS flow 02 exercises: word assembly, single choice, text/fill/rewrite, approved sentence orders, segment correction, Reading choice+evidence, self-recording complete/skip. Incomplete/invalid interaction does not create a grade; no generated/freeform grading.
- Private keys/explanation/Listening transcript withheld before valid submission. After submit, feedback includes approved responses, explanation/example and transcript/evidence flags. Original response snapshots survive retries unchanged, even after later progress.
- Atomic answer/progress/minimal review-inbox writes, one response per attempt position, UUID replay/conflict rules, owner -> attempt locking and deduplicated per-owner/knowledge mistake queue. Concurrent duplicates update once; review failure rolls back the flushed answer/progress.
- All six AC-02.01–06 covered: wrong Listening -> transcript/review; resume at 3; draft edits not submitted; both approved clause orders accepted; one correct of two scored + activity -> 1/2; Reading wrong evidence identified.
- Browser media retry and local self-recording boundary documented. Recording completion/skipping is ungraded and never uploaded. Actual audio assets, Angular UI, curriculum approval/admin and full flow 03 review scheduling are separate inputs/scope.
- Explicit offline local/test SQL examples (Vocabulary B2, Reading C1), tested by importing/remapping fixture IDs and practising both. Not classpath resources and never auto-seeded in production.

## Files and boundaries

- New `src/main/java/com/learningenglish/learning/`: models/repositories, safe DTO/controller/service, reviewed content codec, deterministic grader, domain errors and immutable submission snapshots. [Learning file map](../../modules/learning/FILES.md).
- New `src/main/java/com/learningenglish/review/`: MistakeSource contract, inbox model/repository/service/controller, unique owner/knowledge aggregation and owner-only list. [Review file map](../../modules/review/FILES.md).
- Main [V3 migration](../../../src/main/resources/db/migration/V3__create_learning_and_review_inbox.sql): lessons, versioned questions/ordered refs, attempts/snapshots, submissions and review items, FKs/checks/unique/indexes. Existing V1/V2 remain unchanged.
- AccountRepository lock query + AccountService.lockProfileForLearningWrite provide a narrow service boundary. Learning/review never import account persistence or each other's repositories. Authentication policy/framework versions/POM remain unchanged; no new dependency.
- New five learning test classes plus fixtures; account/reference migration assertions advance from V2 to V3. New `examples/learning-content.sql` and its README are offline only.
- Updated AI index, overview/architecture/API/DB/security/testing, learning/review and affected account/platform/reference memory, AGENTS/readmes, task records/ADR, and `check_memory.py` module routing. No unrelated source refactor, input DOCX change or global configuration update.

## Executed verification

Commands ran from repository root; Maven dependency cache stayed in ignored `.ai/generated/m2`.

| Check | Command/evidence | Outcome |
|---|---|---|
| Compile | `mvn -B -ntp '-Dmaven.repo.local=.ai/generated/m2' -DskipTests compile` | Passed; initial sandbox JAR-access failure resolved with approved execution |
| Standard compile/unit/package/integration | `mvn -B -ntp '-Dmaven.repo.local=.ai/generated/m2' clean verify` | **Passed: 30 unit + 39 integration = 69 tests, 0 failures/errors/skips** |
| Full reference regression | `mvn -B -ntp '-Dmaven.repo.local=.ai/generated/m2' -Preference clean verify` | **Passed: 32 unit + 45 integration = 77 tests, 0 failures/errors/skips** |
| Flyway/Hibernate | Main V2/V3 and optional V1 on H2 PostgreSQL mode; schema validation enabled | Passed; V3 current, no migration checksum edits |
| Native HTTP/Tomcat | LearningHttpIT: real random loopback port, JDK HttpClient cookies + CSRF | Passed: register/rotate session, select B2, catalog, start, hidden keys, submit/replay, review/result, logout then 401; context gracefully stopped |
| Concurrency/atomicity | LearningAtomicityIT with real JPA transactions/threads and test-only review-failure spy | Passed: simultaneous start/answer replays, cross-attempt review upsert, answer/progress/inbox rollback and retry |
| Local SQL content | LearningFlowIT imports offline SQL with fresh test IDs/keys, then practises both lessons | Passed; prevents fixed fixture collisions across dedicated PostgreSQL test reruns |
| Artifact | JDK 17 `jar.exe tf target/be-learning-english-0.0.1-SNAPSHOT.jar` | Reviewed for business modules/V3 and absence of reference code/schema, H2, test classes and offline examples |
| Memory/docs/scripts | Python 3.11.9 `.ai/generated/review-learning.py`; inventory/module index/memory/task reports; py_compile changed helper | Baseline diff/change inventory, local links and test report totals checked; no baseline deletions/POM change |
| Real PostgreSQL | psql discovery; localhost 127.0.0.1:5432 probe; TEST_DB_URL presence check | **Blocked / not run**: psql absent, port unreachable, dedicated URL unset. Tests observed H2; no claim of PostgreSQL compatibility validation |
| Angular/browser audio/mic | No frontend/media host in this repository | Not run; backend contracts/error/no-side-effect behavior covered, actual media/rendering remain client/content inputs |

The 77-test suite includes the standard tests; counts are not additive. New learning coverage is 24 unit + 21 integration = 45 tests. No test failures remain. The first concurrency suite exposed test stubbing through a MANDATORY transactional proxy; the test now stubs the ultimate spy target while preserving the real proxy/transaction boundary, then all concurrency/rollback checks passed. No production validation/security was disabled to pass tests.

## Review and limits

Reviewed question/answer exposure, owner-scoped lookups, session/CSRF inheritance, complete interaction validation, duplicate request semantics, order gates, transaction/lock order, review uniqueness and snapshot/version invariants. Published question versions are immutable through the application; operators must also avoid SQL editing assigned rows and publish new UUID/revision instead. New start keys are explicit new attempts; continue APIs reuse saved attempts. A single learner's writes serialize, deliberately avoiding races across tabs/attempts.

PostgreSQL needs a dedicated test database for the explicit TEST_DB_* command in [TESTING](../../TESTING.md); H2 cannot prove dialect or production concurrency behavior. No curated production course, media files/hosting, UI, recording uploads/speech recognition, full spaced-repetition flow, room or Telegram implementation is claimed. Default production catalog is empty until approved content is provisioned. Offline samples are technical examples, not a validated CEFR curriculum.

Workspace has no Git; saved baseline comparison and direct source review replace unavailable git diff. No Git init/commit, destructive DB action, production migration or deployment. Standard JAR remains in target; runtime requires configured PostgreSQL/DB_* for ordinary operation.

Local ignored evidence: `learning-compile.log`, `learning-standard-build.log`, `learning-reference-build.log`, `learning-final-reference-reports`, `learning-test-summary.json`, `learning-changes.diff`, `learning-change-list.json` under `.ai/generated`; standard reports in target/surefire-reports and target/failsafe-reports. API handoff: [API.md](API.md), [offline examples](../../../examples/README.md).
