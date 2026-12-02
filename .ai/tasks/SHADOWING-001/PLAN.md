# SHADOWING-001

User approved the proposed FE/BE implementation, including new schema and persistence of recordings. Use existing PostgreSQL bytea storage, bounded uploads and seven-day retention; isolate storage behind an interface for future object storage. No cloud resources or production migration are executed by this task.

1. Add immutable shadowing content/segments, private recordings, assessment jobs/results and operator-reviewed content import.
2. Preserve SELF_RECORDING completion/unscored behavior and use public LearningService for attempt ownership/version checks.
3. Add WAV validation, optional FFmpeg conversion, PostgreSQL storage, per-owner quotas, replay-safe uploads, private playback/delete/expiry.
4. Add Azure pronunciation REST gateway with no new dependency, durable leased jobs, bounded retries and explicit disabled configuration.
5. Add Angular segmented player, recording/normalization, save/history/playback/delete, assessment polling and dedicated history page.
6. Verify authorization, immutability/idempotency, job recovery, media validation and FE lifecycle; run Maven/Angular checks and export OpenAPI.
