# Vocabulary CSV inputs

These three user-provided UTF-8 files are **headerless**. Preserve the original files; their byte-level SHA-256 identifies an import batch. Source URLs/licenses and pedagogical/CEFR accuracy are not yet verified.

| File | CSV records | Nonblank records |
|---|---:|---:|
| english_b1.csv | 1,322 | 1,322 |
| english_b2.csv | 783 | 781 |
| english_c1.csv | 987 | 987 |

Known layout defects (unquoted commas and combined POS/IPA/meanings) are handled explicitly by the vocabulary importer, retaining original fields and repair notes. All imported senses remain DRAFT. Repeated content shares canonical entries/senses/contexts while every source occurrence remains auditable.

The files are not application resources and are not loaded at ordinary startup or packaged in the JAR. See [Vietnamese schema/import/question proposal](../docs/VOCABULARY-IMPORT.md) and [task results](../.ai/tasks/VOCABULARY-IMPORT-001/RESULT.md).
