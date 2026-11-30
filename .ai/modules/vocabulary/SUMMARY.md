# Vocabulary catalog and operator CSV import

Verified 2026-11-30, VOCABULARY-IMPORT-001; working tree, no commit. Source root: `src/main/java/com/learningenglish/vocabulary`; schema [V9](../../../src/main/resources/db/migration/V9__create_vocabulary_catalog.sql).

Separate catalog for English entries, unreviewed Vietnamese senses, IPA, topics, level/topic contexts and complete source/batch/record provenance. Missing POS/IPA and unknown source licensing remain explicit. No REST API, scheduled job, automatic seed, question publication or new dependency.

Entry point: [VocabularyImportCommand](../../../src/main/java/com/learningenglish/vocabulary/VocabularyImportCommand.java), packaged PropertiesLauncher, or [PowerShell wrapper](../../../scripts/Import-Vocabulary.ps1). `--check` validates files offline; import requires explicit PostgreSQL DB_*; `--migrate` explicitly enables Flyway updates. Ordinary Spring startup never reads CSVs. Standard JAR main remains LearningEnglishApplication.

Reader supports headerless UTF-8 CSV/quoted newlines; normalizer applies tested source-layout repairs and rejects unknown structures. Files are read/hash-validated before one transaction across supplied batches. Vocabulary-only guard serializes imports, with no other domain locks. Stable identities deduplicate content; hash/version batches make retries idempotent. All source occurrences including blanks retained.

Executed: standard 158 / reference 166 tests passed. PostgreSQL local `learning_english` V8→V9, import and replay verified: 2,721 entries; 2,943 DRAFT senses; 42 topics; 3,022 contexts; 1,566 pronunciations; 3,092 source records (3,090 nonblank). Existing account/question/attempt counts unchanged. CSV source licenses/CEFR and combined senses require review; no questions generated. [Guide/proposal](../../../docs/VOCABULARY-IMPORT.md), [RESULT](../../tasks/VOCABULARY-IMPORT-001/RESULT.md), [FILES](FILES.md), [LOGIC](LOGIC.md), [HISTORY](HISTORY.md).
