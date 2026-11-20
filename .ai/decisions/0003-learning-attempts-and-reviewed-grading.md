# ADR 0003 — reviewed question versions, atomic learning submissions

2026-11-19, LEARNING-001, authorized by the user's request to implement SRS flow 02.

Keep the existing modular monolith and dependencies. Learning depends on account's public profile/locking service and review's narrow MistakeSource/inbox service. It never reads AccountRepository or ReviewItemRepository directly. Review owns per-owner/knowledge aggregation and has no dependency on learning repository implementations.

Use immutable approved question-version rows with private JSON definitions, explicit prompt DTOs and seven interaction types. JSON is plain TEXT for PostgreSQL/H2 portability through existing Jackson, not a new JSON persistence library. Pin ordered version IDs and lesson title/area/level at attempt start. Runtime authoring/edit APIs are outside scope; content changes require new version UUID/revision. Never edit an assigned question row with SQL.

Persist a full immutable submission response snapshot, including original answer, feedback, time and progress-at-submission. Owner/request UUID is the idempotency scope; different payloads under the same UUID conflict. One valid submission per attempt position. Parent owner lock precedes attempt lock in every write, serializing start retries and review aggregation across parallel attempts. Review method is MANDATORY and reacquires the same owner lock in the caller transaction. All answer/progress/inbox changes commit or rollback together. [JPA lock reference](https://docs.spring.io/spring-data/jpa/reference/jpa/locking.html); actual concurrency/rollback tests override mocks only in test context.

Distinct start UUIDs intentionally create distinct practice attempts; continue uses stored IDs, with a global most-recent-unfinished endpoint for Today. Catalog progress is based on the latest attempt for each lesson. Catalog queries are paginated; latest progress is fetched in a batch and lesson question collections use batch loading. Question exposure is limited to current or answered positions; transcript and grading rules never enter unanswered DTOs.

Grading is deterministic against reviewed keys/variants. Sentence order uses stable tile IDs/permutations; error correction and Reading evidence validate both parts. Local recording is self-assessed, complete/skip, never graded or uploaded; audio failure and draft edits do not create submissions. No speech-recognition or media infrastructure added.

Minimal review inbox upsert/list is required for flow 02 wrong-answer acceptance. New mistakes are due immediately and deduplicated by owner/knowledgeKey; the full review session/rescheduling algorithm belongs to flow 03. Production curriculum is not invented. Examples remain an explicit offline local/test SQL import, outside application resources. Main V3 extends immutable V1/V2; no production migration run.

Tradeoffs: writes from a single learner are serialized; future high-volume requirements can revisit lock granularity. JSON snapshots cost storage but preserve exact retry/history behavior. PostgreSQL-specific verification remains an explicit gate if no test DB exists. Frontend/media authoring/hosting and curated course approval remain separate inputs.
