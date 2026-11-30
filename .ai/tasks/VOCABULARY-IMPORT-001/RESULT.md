# VOCABULARY-IMPORT-001 result

Verified 2026-11-30. Implemented and imported into the user-selected existing **local** PostgreSQL database `learning_english`. Working tree; no commit.

## Delivered behavior

- Additive Flyway V9 creates a vocabulary feature independent of learning-question versions: English entries, Vietnamese sense drafts, IPA, topics, level/topic contexts, source/batch/record provenance and a dedicated import guard. V2–V8 unchanged.
- Standalone headerless CSV import uses strict UTF-8/RFC-style quoting, explicit source-layout repairs and complete raw-record/notes retention. Unknown layouts fail before writes. One data transaction spans all files, with rollback on failure and serialization of concurrent imports.
- Stable content identities deduplicate entries/senses/contexts/IPA while all source occurrences remain. A checksum/importer-version batch replays without duplicate writes; changed files append history without deleting old data. All newly imported senses DRAFT, three source licenses UNVERIFIED.
- Separate packaged command supports offline --check, ordinary import against migrated PostgreSQL, and explicit --migrate. No HTTP/JWT/worker startup or ordinary application CSV loading. PowerShell wrapper reads only DB_* from ignored local `.env` and restores process environment. Maven mainClass explicitly retains LearningEnglishApplication as normal application entry point.
- Vietnamese guide covers schema, operator steps, actual results, source data defects and a concrete question-generation proposal including SINGLE_CHOICE JSON, cloze/assembly options, sense-linked knowledge keys, review gates and a future origin-link table. No questions were automatically created/published; no lookup/admin API was added.

## Actual local PostgreSQL evidence

User selected existing `learning_english`, filled local ignored connection configuration, and authorized schema/data work in the request. Preflight verified a local host/port 5432 and database name before writes. Existing schema was V8. The final standard JAR applied **only V9** and imported the three files on PostgreSQL 18.7.

| Measure | Actual result |
|---|---:|
| vocabulary_entry | 2,721 |
| vocabulary_sense | 2,943 (all DRAFT) |
| vocabulary_topic | 42 |
| vocabulary_sense_context | 3,022 |
| vocabulary_pronunciation | 1,566 |
| vocabulary_import_batch | 3 |
| vocabulary_import_record | 3,092: 3,090 IMPORTED + 2 BLANK |
| Repaired headword-comma records | 14 |
| Source licenses UNVERIFIED | 3 |

| File | SHA-256 | Records / nonblank / saved |
|---|---|---|
| english_b1.csv | ae47b7a2b346f4a021537caac7a6253aef6c66b8ebc34e8a27f17f2be776295f | 1322 / 1322 / 1322 |
| english_b2.csv | d2ae6261b15fa02e7533a9e9f52248b49a469dc64bf2f919b88679287904dcda | 783 / 781 / 783 |
| english_c1.csv | 9d925cc87efd699d064a4e790473d3391d5788f0ece16cf542a9d7a88b080026 | 987 / 987 / 987 |

Distinct contexts by source level: B1 1,322; B2 764; C1 936. Entry counts by level overlap: B1 1,176; B2 707; C1 934. These are file labels, not independently certified CEFR.

Second execution returned `replayed=true` for all three batches with unchanged totals. Read-only postflight verified Flyway V9 success and existing account/question/attempt **counts unchanged**; no individual account data was exported. Input CSV bytes remained unchanged. A local connection file was created and filled by the user; it is Git-ignored and contains no committed credentials.

## Checks and exact commands

| Command/check | Result |
|---|---|
| `mvn '-Dtest=VocabularyCsvReaderTest,VocabularyCsvNormalizerTest' '-Dit.test=VocabularyImportIT' clean verify` | Passed initial targeted checks: 6 unit + 4 integration before additional input/concurrency tests were added. |
| `mvn clean verify` | **Passed: 158 tests**, 65 unit + 93 integration, zero failure/error/skip. |
| First `mvn -Preference clean verify` | Failed solely because ReferenceItemIT still expected schema version 8; updated that assertion to 9, matching the two main test assertions. |
| Repeated `mvn -Preference clean verify` | **Passed: 166 tests**, 67 unit + 99 integration, zero failure/error/skip. |
| `mvn clean package '-DskipTests'` | Passed final standard rebuild after switching from reference; tests deliberately skipped here after the separate successful verification runs. |
| JAR contents | V9/importer present; reference classes/schema and H2 absent. No CSV datasets included as resources. |
| `.\scripts\Import-Vocabulary.ps1 -CheckOnly` | Passed using standard packaged command; all three exact checksums/counts printed; no DB access. |
| `.\scripts\Import-Vocabulary.ps1 -Migrate` | **Passed on actual local learning_english**: V8→V9 and all files imported. |
| `.\scripts\Import-Vocabulary.ps1` | **Passed actual replay**: three replayed=true batches, counts unchanged. |
| Read-only psql before/after | Correct local DB/version; per-file provenance totals, all-DRAFT senses, repair counts and unchanged existing account/question/attempt counts verified. Password passed through child process environment only, never command text/output. |
| PowerShell parser, fenced JSON/commands, local Markdown links | Passed. |
| `git diff --check`, new-file whitespace checks, scope review | Passed (normal LF/CRLF notices only). Prior user data and `docs/vi-extract.jsonl` untouched; no secrets in task/source diff. |

Local execution evidence is kept under ignored `.ai/generated/`: vocabulary-standard-check.log, vocabulary-reference-check.log, vocabulary-standard-package.log, vocabulary-local-import.log, vocabulary-local-replay.log, vocabulary-local-verification.txt. Final package rebuild removes earlier target test reports; the build-output evidence remains in these logs. No production deployment, destructive SQL, dependency change or automatic generated curriculum.

## Changed files

- `src/main/resources/db/migration/V9__create_vocabulary_catalog.sql`.
- Five classes under `src/main/java/com/learningenglish/vocabulary/`: VocabularyCsvReader, VocabularyCsvNormalizer, VocabularyImportFiles, VocabularyImportService, VocabularyImportCommand.
- Four test classes under `src/test/java/com/learningenglish/vocabulary/`: reader/normalizer/files unit tests and VocabularyImportIT.
- Latest-schema assertions only in AccountFlowIT, ReviewHistoryMigrationIT and optional reference ReferenceItemIT.
- `pom.xml` mainClass selection; `scripts/Import-Vocabulary.ps1`.
- `docs/VOCABULARY-IMPORT.md`, docs README/navigation and a superseding note in VOCABULARY-DATA.md; `data/README.md` (original CSVs unchanged).
- `.ai/INDEX.md`, DATABASE.md, ARCHITECTURE.md, TESTING.md; vocabulary SUMMARY/FILES/LOGIC/HISTORY; learning SUMMARY; this PLAN/RESULT.
- Local ignored `.env` operator configuration, excluded from version control.

## Limits and follow-up proposal

CSV semantics/CEFR/license remain unverified, IPA/POS missing in many rows and some meanings combine several POS/alternatives. Draft records deliberately do not enter QuestionBank. Review/split source senses before generating questions; preserve provenance and stable sense-based knowledge keys; validate with existing codec/grader and publish new immutable versions only after review. Public lookup, editorial workflow, question-origin links and generation are proposals, not implemented features.

Existing Flyway warns that PostgreSQL 18.7 is newer than its tested support range (up to 17); actual local migration/import/replay succeeded. Dependency versions were kept unchanged. Full regression suites used H2; only migration/import/replay and aggregate SQL verification were additionally run on the user's actual PostgreSQL, not the entire destructive test-fixture suite.
