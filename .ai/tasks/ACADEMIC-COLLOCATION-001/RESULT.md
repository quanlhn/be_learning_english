# ACADEMIC-COLLOCATION-001 result

Date: 2026-12-23. No commit made. At the user's request, local PostgreSQL `learning_english` was migrated V13→V14 and imported: `inserted=2468`; replay `inserted=0, unchanged=2468`.

- V14 adds `vocabulary_collocation`. `VocabularyCollocationFile` validates the CSV, `VocabularyImportService.importCollocations` writes it, `VocabularyCollocationImportCommand` and `scripts/Import-Collocations.ps1` run it.
- `mvn clean verify`: 210 tests passed (89 unit + 121 integration, H2). `mvn -Preference clean verify` was not run.
- Disposable PostgreSQL 18 instance, since removed: fresh V14 migration, `inserted=2468`, replay `inserted=0, unchanged=2468`, then the existing B1/B2/C1 importer succeeded on the same database; 18 collocations shared an entry that has a Vietnamese meaning. V13→V14 upgrade with existing rows is covered on H2 only.

## Limits

- Source license unchecked: `license_code=UNVERIFIED`. The CSV is not stored in this repository.
- Entries have no meaning, level or topic, so lookup and lesson generation do not use them.
- `entry_id` is the primary key: a second list containing the same phrase is rejected.
- Changed content is rejected, not updated.
