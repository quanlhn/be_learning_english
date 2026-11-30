# VOCABULARY-IMPORT-001

Date: 2026-11-30. User explicitly requests a vocabulary database extension, import of `data/*.csv`, and a proposal for deriving questions. This authorizes additive schema/data implementation; no security/API/dependency change is planned.

## Acceptance and approach

1. Inspect all three headerless UTF-8 CSVs. Preserve every record, including blanks and duplicate occurrences, raw fields and repair notes. Resolve structurally malformed rows with explicit source-layout rules (balanced headword parentheses, two known B1 split topics and the single grouped IPA layout); hash every input file. Unknown layouts fail before writes, without inferring meanings.
2. Add Flyway V9 for a vocabulary feature separated from immutable learning questions: source/import provenance, entries, Vietnamese senses, pronunciations, topics, level/topic contexts and original source records. Unknown source licenses and unreviewed content remain explicit.
3. Implement a dependency-free CSV reader, deterministic normalizer and atomic/idempotent importer using existing Spring JDBC/transaction components. No automatic CSV load at ordinary application startup and no public import API. Provide an offline command against explicitly configured PostgreSQL; stable content keys avoid duplicates across levels/topics/retries.
4. Test real supplied files, structural repairs, quoted/multiline CSV, rollback, deduplication, repeated imports, source-hash conflicts and V8→V9 compatibility. Update existing latest-migration assertions.
5. Run standard/reference verification as appropriate and inspect diff. Import into the user-confirmed database if connection access is available; independently verify schema/import against a dedicated test database. Never assume the running local PostgreSQL is the target or expose credentials.
6. Write Vietnamese schema/import/results documentation plus a concrete question-generation proposal (sense-linked draft → review → immutable approved question), and update affected module/project memory.

## Initial evidence

- `english_b1.csv`: 1,322 records; mixed 4/5/6 columns.
- `english_b2.csv`: 783 records including 2 blank records; mixed 5/6 columns, repeated content.
- `english_c1.csv`: 987 records; malformed unquoted commas in headwords lead to 5–8 columns.
- Files have no header. Some IPA/POS values are missing; parentheses can be usage information, not POS. File level is a source label, not independently certified CEFR.
- No DB_* connection variables are set. PostgreSQL 18 service is running, but target/access are unknown; clarification requested while implementation continues.
