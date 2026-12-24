# ACADEMIC-COLLOCATION-001

Date: 2026-12-23. User approved an additive V14 table and an operator import for The Academic Collocation List. No security/API/dependency change. Applying it to a real database is left to the operator.

1. The source has phrases and parts of speech only: no meaning, level or topic. `vocabulary_sense`, `vocabulary_sense_context` and `vocabulary_import_record` therefore cannot hold it. Store the phrase in `vocabulary_entry` (needs no meaning) plus one `vocabulary_collocation` detail row.
2. Cleaning happens outside this repository (`dic-asset/academic_collocations.py`), producing a 10-column CSV with a header. The backend validates that file strictly before opening a transaction.
3. Reuse `VocabularyImportService` for the guard, entry identity and source rows. Replays write nothing; changed content for an existing entry or source number fails and rolls back.
4. Test validation, import, replay, sharing an existing entry, conflicts/rollback and V13→V14; update latest-version assertions; run `mvn clean verify`.
