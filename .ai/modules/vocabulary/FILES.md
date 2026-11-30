# Vocabulary file map

Verified 2026-11-30. All source paths relative to repository root.

| Path | Responsibility | Verification |
|---|---|---|
| `src/main/resources/db/migration/V9__create_vocabulary_catalog.sql` | Additive catalog, provenance, constraints, indexes and import guard; earlier migrations unchanged | VocabularyImportIT V8 upgrade; actual PostgreSQL migration |
| `src/main/java/com/learningenglish/vocabulary/VocabularyCsvReader.java` | Headerless CSV quoting/BOM/record/field limits | VocabularyCsvReaderTest |
| `src/main/java/com/learningenglish/vocabulary/VocabularyCsvNormalizer.java` | Explicit B1/B2/C1 adapters, structural repair notes, Unicode/POS handling | VocabularyCsvNormalizerTest; actual source files |
| `src/main/java/com/learningenglish/vocabulary/VocabularyImportFiles.java` | Pretransaction validation, strict UTF-8, byte SHA-256, raw/notes JSON | VocabularyImportFilesTest |
| `src/main/java/com/learningenglish/vocabulary/VocabularyImportService.java` | Prepared JDBC writes under TransactionTemplate; guard, deduplication and replay | VocabularyImportIT, PostgreSQL import/replay |
| `src/main/java/com/learningenglish/vocabulary/VocabularyImportCommand.java` | Standalone PostgreSQL/Flyway/check entry point, safe error summaries | Packaged command check/migrate/replay |
| `scripts/Import-Vocabulary.ps1` | Load only DB_* from ignored connection file, launch JAR, restore environment | Parser check and actual import/replay |
| `src/test/java/com/learningenglish/vocabulary/` | Unit and migration/import/rollback/concurrency checks | Standard/reference verify |
| `data/english_b1.csv`, `english_b2.csv`, `english_c1.csv` | User-provided originals, unchanged; not packaged/autoloaded | Checksums in task RESULT |
| `docs/VOCABULARY-IMPORT.md` | Schema, commands, actual results and question proposal | Source-backed guide |
