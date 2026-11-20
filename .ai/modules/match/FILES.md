# Match file map — verified 2026-11-19

Source root: `src/main/java/com/learningenglish/match`.

| Files | Responsibility | Evidence |
|---|---|---|
| MatchController, MatchDtos | Private room operations, bounded configuration/names/answers and explicit ranking/privacy DTOs | MatchFlowIT, ReviewMatchHttpIT |
| MatchService | State/membership/host checks, fixed slots, answer replay, finalization and atomic review integration | Flow/concurrency/rollback tests |
| MatchRoom, MatchPlayer, MatchAnswer | Frozen content/timing, per-room public player identity, private grade and immutable receipt | JPA/migration/flow tests |
| *Repository | Locked room lookups, unique room/player/request/position state and due-room batch | Capacity/replay/parallel-finalization tests |
| MatchRanking | Score/correct-time ordering and competition ties, whitelisted public rows | MatchRankingTest + flow tests |
| MatchDeadlineJob | Bounded fixed-delay elapsed-room completion, safe retry after error | Manual sweep integration test + enabled scheduling wiring in application |
| `src/main/resources/db/migration/V6__create_quick_matches.sql` | Room/player/question/answer FKs/checks/unique/indexes | Flyway/Hibernate and V3->V6 upgrade test |

Tests under `src/test/java/com/learningenglish/match` and shared `testing/ReviewMatchHttpIT.java`; deterministic clock/support under `testing/ReviewMatchSupport.java`. QuestionBank API/selection remains in learning and has its own integration tests.
