# VOCABULARY-GENERATION-001 result

Verified 2026-11-30. Delivered reusable service + standalone operator CLI and created draft content from the imported vocabulary on the already authorized local `learning_english` database. No agent commit/staging/reset; pre-existing staged/unstaged work and input data preserved.

## Implemented behavior

- Deterministic SINGLE_CHOICE English→Vietnamese generator by level/optional topic, total limit 1..5000, lesson size 1..50; grouping never mixes topic/level. Three same-topic/level/POS distractors exclude the same headword, other known meanings of that headword and obvious translation overlaps. Answer positions vary deterministically. No invented examples/audio, LLM, external call or dependency.
- Structural ambiguity/combined source notes, duplicate sense knowledge in a run and insufficient distractors are explicit skips. Source snapshots retain file/checksum/importer version/record/license/notes for target and distractors, with semantic/CEFR/license review flags.
- V10 adds generation run specification/plan/hash/state/review metadata plus generated lessons/question origins. V2–V9 unchanged. Preview/show are repeatable-read read-only transactions. Generate is one guarded write transaction; same UUID/specification returns the stored run and changed parameters conflict.
- Vocabulary owns catalog/run/provenance and its guard. Public LearningContentAuthoringService owns all learning question/lesson persistence, requires a caller write transaction and reuses QuestionCodec/QuestionGrader. Vocabulary does not access learning repositories/tables directly. No account/room/Telegram locks or network/file I/O under the guard.
- Drafts use approved=false/published=false. Publish requires the exact reviewed hash, checks recorded plan integrity, complete origins and draft definitions/metadata/references, then appends approved UUID/revisions and switches only generated lessons' current references atomically. Drafts and previously assigned question/results stay unchanged. Published replay creates no extra versions; partial failure rolls back.
- Standalone command actions topics/preview/generate/show/publish; strict action-specific flags, explicit --migrate and new output files. Reports contain private answer rules and are operator-only. Shared PowerShell launcher loads only DB_* from ignored .env and restores environment; CSV wrapper remains compatible. Import command now accepts current migrated schema instead of hardcoded V9.
- No learner/admin REST endpoint, security-policy change, startup seed, scheduled worker or dependency upgrade. Existing learning APIs consume published generated lessons. Admin HTTP requires a separate role/policy decision; future controller can call the implemented service.

## Actual local database

Read-only preflight confirmed local `learning_english`, schema V9, vocabulary entries/senses 2721/2943, five accounts and zero lessons/questions/attempts. Standard JAR applied **only V10** on PostgreSQL 18.7. Source files/credentials were not printed or modified.

| Level | Source contexts | Draft questions | Draft lessons | Skipped |
|---|---:|---:|---:|---:|
| B1 | 1322 | 1129 | 117 | 193 |
| B2 | 764 | 479 | 55 | 285 |
| C1 | 936 | 747 | 80 | 189 |
| Total | 3022 | **2355** | **252** | **667** |

All three generation runs DRAFT, all 2,355 questions unapproved, all 252 lessons unpublished; 2,355 source origins. At most 10 questions per lesson, positions contiguous from 0; zero duplicate knowledge keys within a run. Skips: ambiguous source structure 510, duplicate knowledge 76, insufficient distinct distractors 81. Nothing skipped was deleted from the vocabulary catalog.

Generation output hashes exactly matched the preceding previews. Same-request B1 generate replay and C1 show matched stored snapshots; existing CSV importer replay on V10 passed. Read-only SQL postflight verified zero approved questions/published lessons, valid position counts, and unchanged vocabulary entries/senses/source records (2721/2943/3092), account and attempt counts. Actual UUIDs/content hashes and local report paths: [GENERATED-RUNS.json](GENERATED-RUNS.json).

Unreviewed local content was **not published**. Publication, scoring and pinned-version behavior were executed in integration tests, not assumed from the existence of drafts.

## Checks

| Exact command/check | Result |
|---|---|
| `mvn '-DskipTests' compile` | Passed initial compile. |
| `mvn '-Dtest=VocabularyLessonGeneratorTest' '-Dit.test=VocabularyLessonGenerationIT' clean verify` | Passed initial targeted generation checks. |
| Final `mvn clean verify` | **Passed 172**: 70 unit + 102 integration, zero failures/errors/skips. |
| Final `mvn -Preference clean verify` | **Passed 180**: 72 unit + 108 integration, zero failures/errors/skips. |
| `mvn clean package '-DskipTests'` | Passed final standard rebuild after reference; tests skipped only here after full verification above. |
| Standard JAR contents | V10 and generation/authoring present; reference classes/schema and H2 absent; raw CSVs not packaged. |
| PowerShell parser for all three launchers | Passed. Initial manual wrapper smoke check caught array-expression grouping; fixed and retested successfully. |
| `.\scripts\Import-Vocabulary.ps1 -CheckOnly` | Passed after shared-launcher extraction, original checksums unchanged. |
| Packaged VocabularyLessonGenerationCommand `--help` | Passed without DB access. |
| `.\scripts\Generate-VocabularyLessons.ps1 -Action topics -Level B1 -Migrate -OutputFile ...` | Passed actual local V9→V10 and topic listing. |
| `-Action preview -Level B1/B2/C1 -Limit 5000 -LessonSize 10 -OutputFile ...` | Passed on local PostgreSQL, no content writes. |
| `-Action generate -Level B1/B2/C1 -Limit 5000 -LessonSize 10 -RequestId <recorded UUID> -OutputFile ...` | Passed, exact previews became stored drafts. |
| Same B1 generate request, C1 `show`, CSV importer replay | Passed native PostgreSQL; no duplicate content. |
| Read-only psql preflight/postflight | Passed local target/schema, counts, source links, contiguous positions and no duplicate knowledge in a run; no personal data export. |
| JSON/PowerShell examples, local doc links and task whitespace/diff checks | Passed. |

Evidence is in ignored `.ai/generated/vocabulary-generation-{targeted,standard,reference,package}.log`, preflight/postflight text, migration/create/replay logs and generation preview/draft/show JSON. Reports can be recovered from the database with show; they need not be committed. Final clean package removes target test reports; full build-output logs above remain. No production/server connection or deployment was performed.

## Changed files

- New `src/main/resources/db/migration/V10__create_vocabulary_generation.sql`.
- New vocabulary classes VocabularyLessonGenerator, VocabularyLessonGenerationService, VocabularyLessonGenerationCommand; current-schema validation in VocabularyImportCommand.
- New learning public boundary LearningContentAuthoringService.
- New tests: VocabularyLessonGeneratorTest, VocabularyGenerationFixtures, VocabularyLessonGenerationIT, VocabularyGeneratedLearningIT and LearningContentAuthoringServiceTest.
- Latest-migration assertions updated to 10 in AccountFlowIT, ReviewHistoryMigrationIT, VocabularyImportIT and optional ReferenceItemIT.
- New Generate-VocabularyLessons.ps1 and shared Invoke-VocabularyCommand.ps1; Import-Vocabulary.ps1 delegates to shared loader, preserving its flags.
- New docs/VOCABULARY-GENERATION.md, README navigation, superseding note in VOCABULARY-IMPORT.md.
- Updated affected index/database/architecture/testing and learning/vocabulary memory; current PLAN/RESULT/run manifest.

## Remaining limits

Templates do not establish pedagogical quality or detect all semantic synonyms; source licensing, CEFR and ambiguous senses require editorial review. Only four-option SINGLE_CHOICE is implemented; no example-driven cloze, media generation, draft editor or partial-run publication. Hash acknowledgment is an explicit operator action, not a substitute for review or public authorization. Existing approved revisions remain candidates until a separate retirement workflow exists.

Full test suites ran on H2. Native PostgreSQL additionally verified migration, preview/draft generation, show/replay and importer compatibility; publication was tested on H2 through real HTTP learning APIs. Existing Flyway emits its PostgreSQL-18 support-range warning; local operations succeeded and no dependency was upgraded.
