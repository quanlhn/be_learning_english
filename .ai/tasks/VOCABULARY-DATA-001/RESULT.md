# VOCABULARY-DATA-001 result

Verified: 2026-11-30. Documentation/research task; no commit.

## Delivered

- `docs/VOCABULARY-DATA.md`: Vietnamese guide with source-linked schema analysis, dictionary download/API options, Vietnamese coverage distinctions, translation options, provenance/licensing, staging, existing SQL sample import and API verification, immutable revisions and proposed future dictionary model.
- `docs/README.md`: one navigation row linking the guide; preserved existing Windows/server documentation edits.
- `.ai/modules/learning/SUMMARY.md`, `HISTORY.md`: guide discovery and exact verification results. No business behavior, security policy, migration, dependency or configuration change.
- This task's `PLAN.md` and `RESULT.md`.

## Findings

- Existing model is lesson/question content, not a normalized dictionary. V3, QuestionDefinition, QuestionCodec, LearningService and QuestionBank determine the import format and publication rules.
- Kaikki raw downloads include Vietnamese-edition JSONL; English-edition entries can also include Vietnamese translations. Kaikki's language-specific Vietnamese dictionary page is a different dataset: Vietnamese headwords from English Wiktionary. Coverage/quality of complete dumps remains unmeasured.
- Verified official pages for vi.wiktionary bank/dumps, Kaikki raw/English/bank, Wiktextract schema, DictionaryAPI, Princeton WordNet license, Google Cloud Translation languages/REST, LibreTranslate languages/API, MediaWiki parse and Wikimedia reuse terms. Primary links are next to claims in the guide. The historical Leipzig FVDP URLs returned 404; they are not the primary recommendation.
- `published=false` does not isolate approved questions from match/Telegram selection. Prior approved revisions also remain candidates; retirement is a future design concern, not an implemented feature.

## Checks

| Command/check | Result |
|---|---|
| `.\mvnw.cmd '-Dtest=QuestionCodecTest' '-Dit.test=LearningFlowIT' clean verify` | Failed before build: existing wrapper throws `Cannot index into a null array` in PowerShell. Wrapper was not modified. |
| `mvn '-Dtest=QuestionCodecTest' '-Dit.test=LearningFlowIT' clean verify` in restricted sandbox | Blocked at parent POM resolution by network permission (`Permission denied`). |
| Same direct Maven command with approved escalation | **Passed, BUILD SUCCESS**: QuestionCodecTest 3 and LearningFlowIT 16, total 19; zero failures/errors/skips. Includes `localExampleSqlCanBeImportedAndBothLessonsAreUsable` and pinned-revision/approval checks. |
| PowerShell `ConvertFrom-Json` over fenced JSON examples | Passed: 2 JSON blocks parsed. |
| PowerShell language parser over fenced PowerShell examples | Passed: 3 blocks parsed; commands were not executed against external services/live DB. |
| Relative local links in guide, task notes and learning memory | Passed after task result creation; no missing file target. |
| `git diff --check` and task change inspection | Passed; only line-ending notices. Existing `docs/SERVER-DEPLOYMENT.md`, `docs/WINDOWS-SERVER.md`, `.ai/tasks/DOCS-WINDOWS-SERVER-001/` and pre-existing README edits preserved. |

Tests used default test H2 PostgreSQL mode with Flyway, not real PostgreSQL. Full suite/reference profile not run for this documentation-only task. No bulk dictionary download, translation request, crawler execution, real-media validation, live DB/production import, deployment or schema migration was performed.

## Remaining considerations

Dataset coverage, source-to-sense alignment, pedagogical/CEFR review, actual translation quality and per-entry/media reuse rights need verification on the selected batch. Public attribution delivery, a full dictionary schema, automatic importer and retirement mechanism are proposals requiring separate implementation/approval. The current guide and existing SQL sample can be used on a dedicated scratch DB without those features.
