# Vocabulary import logic

Verified 2026-11-30. [Source map](FILES.md).

- ImportFiles reads all three UTF-8 headerless files, retaining parsed raw fields and notes; byte hashes are calculated before any DB transaction. Size/record/field limits reject unsupported input. Reader retains first records, blanks, quoted commas/newlines and trailing empty columns.
- Normalizer repairs recognized layouts: two B1 split topics, B1 grouped IPA row and commas within balanced headword parentheses; extracts explicit POS labels. It preserves ambiguous combined meanings/usage instead of fabricating atomic senses or CEFR. Unknown layouts abort preflight.
- ImportService owns a TransactionTemplate spanning all supplied batches. First takes vocabulary_import_guard FOR UPDATE; no account/room/Telegram lock or external I/O occurs under it. All CSV values use JDBC parameters; SQL identifiers are internal fixed literals.
- Source identity is filename under project-csv namespace; batch identity includes filename, byte checksum and importer version. Complete identical replays perform no data writes. Changed bytes append a batch; prior content/provenance remain.
- Entry identity retains headword case; lookup_text is separately case-folded. Sense identity includes entry/POS/normalized Vietnamese meaning. Topic identity folds case. Context identity includes sense/topic/level; IPA identity includes entry/IPA. Stable UUIDs and unique hashes prevent accidental overwrite; conflicts fail/rollback.
- Every parsed record receives provenance; blanks have no content link. Nonblank records link context and optional pronunciation. Newly inserted senses DRAFT, source licenses UNVERIFIED; replay never changes review status.
- Command requires PostgreSQL DB_* and main migration location only; migration runs only with --migrate. No normal-startup CSV import, API, worker, JWT requirement or generation service. Explicit Maven mainClass preserves standard application startup.
- Dictionary editing/splitting, question-origin links, retirement, public lookup and draft generation are future work in the guide. Existing learning question rows/results remain independent and immutable.
