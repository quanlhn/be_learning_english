# ADR 0004 — review sessions and server-timed quick matches

2026-11-19, REVIEW-MATCH-001, authorized SRS flows 03/04. Preserve Boot/Java/Maven/dependencies and session/CSRF policy; new endpoints are private.

Use a content-only QuestionBank service (repo/codec/grader) for review/match reuse; learning still calls only the inbox boundary. No service injection cycle. SnapshotJson and UTC Clock are small shared components reused by both new flows. Question definitions add optional hint with a compatible old constructor/JSON shape. Candidate banks load in batches of 64; immutable assigned IDs and original result snapshots remain authoritative.

Review: owner-row lock serializes start/hint/answer/source ingestion, due item list is pinned once, server records hint retrieval, and response/history/schedule commit atomically. Defaults are configurable wrong 15m < assisted 6h < independent 1d with doubling/cap 30d. Sources retain one owner/knowledge schedule and append-only per-event history. TELEGRAM is an internal trusted contract only; bot implementation remains flow 05.

V4 is additive review/history/session schema; nullable lesson/web-response pointer supports non-web mistakes. V5 Java migration backfills every existing wrong web response from JSON rather than relying on vendor-specific JSON SQL. Existing count/schedule are preserved. V6 persists rooms/players/answers. V1–V3 stay unchanged. [Flyway Java migration reference](https://documentation.red-gate.com/fd/java-based-migrations-273973387.html).

Matches use REST polling and fixed server UTC slots, avoiding a new WebSocket dependency. Common version list/timeline freezes at host start, every unsafe request retains CSRF, and no grading feedback/score is exposed during play. Server receive time after room lock determines eligibility; deadline boundary is late. Only correct answer time participates in ranking, equal metrics share competition rank. Public leaderboard is an explicit five-field DTO; private mistakes derive only from current member identity.

Lock order: existing room first for join/ready/start/answer/finalize; finalization then acquires all member owner locks in sorted UUID order before inbox calls. Learning/review take owner -> their own attempt/session and never a room lock. Room creation takes owner lock but never locks/reconciles an existing room on replay. This avoids cycles across concurrent rooms while preserving account/inbox aggregation. Finalization is one transaction, marks room finished once and retries safely on failure; skips never create review mistakes.

Elapsed rooms finalize through a bounded scheduled sweep even without clients, plus read reconciliation. [Spring scheduling](https://docs.spring.io/spring-framework/reference/6.2/integration/scheduling.html). No realtime message broker, new dependency, production migration/deployment or content seed. Production PostgreSQL concurrency/upgrade still needs a dedicated database gate; H2 tests are not that evidence.
