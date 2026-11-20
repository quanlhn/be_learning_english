# REVIEW-MATCH-001 — SRS traceability

Verified 2026-11-19 against [SRS v1.1](../../../SRS-Website-Hoc-Tieng-Anh.docx), flow 03 paragraphs 112–160 and flow 04 paragraphs 162–187.

| Requirements | Implementation / evidence |
|---|---|
| FR-03.01–03, FR-03.06–09 | Own due summary/inbox/history, one owner+knowledge item, due-now new mistakes, source/event dedup; ReviewFlowIT and legacy learning regression |
| FR-03.04/10, AC-03.03 | Due-order fixed session, approved alternate same-area/level question or original fallback; web+match mistakes share one item/history; ReviewFlowIT/MatchFlowIT |
| FR-03.05/14, AC-03.01 | One DB schedule, source-aware trusted TELEGRAM ingestion contract and filterable current due selector; internal integration tested. Actual bot/webhook/send scheduling belongs to flow 05 |
| FR-03.11–13, AC-03.02/04/05 | Persisted answers/hint outcome/next due, configurable wrong < assisted < independent delays, capped growth, original snapshots and outcome summary; policy/flow/HTTP tests |
| ALT-03.01–05 | NO_HISTORY/NOT_DUE states, next due time, resume first unanswered, original UUID replay, concurrent replay once; ReviewFlowIT and native HTTP test |
| FR-04.01/02 | Waiting/config/invite/join/own ready/host start/shared version/timeline; MatchFlowIT, QuestionBankIT and native two-browser test |
| FR-04.03 | Correct=1, wrong/skip=0, correct-answer time tie-break, equal metrics share rank; MatchRankingTest + shared timeline tests |
| FR-04.04, AC-04.01 | Stable common whitelist-only ranking, membership guards and /me mistakes only; no other-player answer route; match/HTTP tests |
| ALT-04.01, AC-04.02 | Invalid/full/started room errors, same-account reconnect, original response retry, strict deadline and no extra score; match tests |
| SYS-02/03 | Reviewed pinned question IDs, owner-only review history, idempotent snapshots, DB uniqueness, transaction/lock order, background deadline completion and finalization rollback/retry |

Upgrade test migrates V3 data to V6 and backfills all earlier web mistakes without changing existing count or schedule. Existing flows 01/02 and reference/prod-isolation tests remain enabled. [API](API.md), [PLAN](PLAN.md), [RESULT](RESULT.md).

Scope is backend; Angular rendering/polling and real media/curated content remain client/content inputs. No live Telegram integration, production migration/deployment or dependency upgrade is claimed.
