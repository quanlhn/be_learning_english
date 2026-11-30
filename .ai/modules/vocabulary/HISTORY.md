# Vocabulary history

## 2026-11-30 | VOCABULARY-IMPORT-001
- User authorized schema extension and CSV import into existing local `learning_english`; connection provided through ignored `.env` without credentials in docs/logs.
- Added V9, standalone importer, source-aware normalization/provenance and PowerShell wrapper; no public API/security/dependency change or automatic question generation.
- `mvn clean verify`: 158 passed; `mvn -Preference clean verify`: 166 passed, zero failures/errors/skips after updating all three latest-version assertions to V9. Final standard package rebuilt with `mvn clean package '-DskipTests'`; tests executed separately.
- Actual PostgreSQL 18.7 V8→V9/import/replay succeeded: 2,721 entries, 2,943 DRAFT senses, 42 topics, 3,022 contexts, 1,566 IPA, 3,092 raw records including 2 blanks. Prior account/question/attempt counts unchanged. Existing Flyway reports PostgreSQL 18 version-support warning; versions unchanged.
- License/CEFR/semantic quality, combined senses and future question-generation review remain open. [Guide](../../../docs/VOCABULARY-IMPORT.md), [RESULT](../../tasks/VOCABULARY-IMPORT-001/RESULT.md). No commit.
