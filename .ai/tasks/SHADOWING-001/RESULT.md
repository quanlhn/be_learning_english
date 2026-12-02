# SHADOWING-001 — 2026-12-01

Implemented the user-approved shadowing proposal in the existing backend and Angular application. PostgreSQL bytea is the working storage implementation; no cloud resource/account is needed for recording persistence. No dependencies added, commits made, deployment performed, production database migrated or learner audio sent to an external provider during implementation.

## Delivered

- V11 adds six tables for media, immutable exercises/segments, private takes, leased assessment jobs and normalized results. Existing migrations remain unchanged; migration expectations in four existing tests now track V11.
- Nine authenticated operations implement attempt-bound exercise reads, model audio, replay-safe upload, paged private history/detail, playback/delete and asynchronous assessment/status. Owner locks serialize upload/quota/idempotency; audio is binary, not Base64. Existing OpenAPI operations/schemas are semantically unchanged.
- PCM WAV is validated from RIFF chunks/format/duration/RMS; default 30-second/2 MiB cap, seven-day retention, 100 uploads/30 jobs per owner/UTC day. PostgreSQL storage has a boundary for future object storage adapters; cloud adapters are not implemented.
- Optional FFmpeg conversion restricts containers/demuxers, input protocols, timeout/output size. Default FE normalizes WAV itself, so FFmpeg is not required for the browser flow.
- Azure short-audio REST gateway uses server-side credentials and immutable reference text; overall and word/phoneme feedback remain separate from quiz grades. Full-response timeout/cancellation and a bounded response subscriber prevent stuck or oversized provider responses. Durable token leases recover after worker crashes; retries are bounded; delete/expiry cancel queued work. Slow provider calls run on a separate scheduler and outside DB transactions.
- Reviewed operator import checks manifest/audio, prints a content hash and requires that exact reviewed hash for atomic publication through the Learning authoring boundary. --check needs no database. Importer never migrates automatically; existing IDs/content are immutable.
- [Guide](../../../docs/SHADOWING.md), example manifest, .env.example, README/navigation, OpenAPI and module memory updated.

## Validation

All commands used Java/Maven already installed with the existing `.ai/generated/m2` cache; elevated tool execution was needed for existing cache/build directory access.

```powershell
mvn -o -B -ntp '-Dmaven.repo.local=.ai/generated/m2' '-Dtest=WavAudioTest,AzurePronunciationGatewayTest' '-Dit.test=ShadowingFlowIT,OpenApiContractIT' '-Dopenapi.export=docs/swagger.json' -Preference clean verify
mvn -o -B -ntp '-Dmaven.repo.local=.ai/generated/m2' clean verify
```

- Focused reference/export: BUILD SUCCESS (4 unit + 6 integration at that run). Subsequently expanded gateway timeout/size tests are included in the final standard suite.
- Final standard: BUILD SUCCESS, **185 tests = 77 unit + 108 integration**, zero failures/errors/skips. Logs: shadowing-focused.log, shadowing-standard.log (ignored).
- Tests cover ownership/unauthenticated reads, WAV validation/silence/boundary, concurrent upload replay, context conflicts/quota, actual binary playback, unscored lesson completion, job result persistence, provider headers/configuration, sanitized auth failure, whole-response timeout/cancellation, response size cap, stale leases, retry cap and expiry/delete semantics. Provider is mocked; no live Azure call.
- JAR inspected: V11 present, no reference classes. Packaged ShadowingImportCommand --check succeeded against a six-second test-only tone fixture; no content was published.
- OpenAPI export semantically preserves all previous paths/schemas and adds nine shadowing operations. git diff --check passed.

## Operational limits

Real PostgreSQL/server migration, live microphone/mobile-device QA, real Azure scoring/latency/quality/cost and installed-FFmpeg conversion were not exercised. Automated persistence uses H2 PostgreSQL mode. Supply reviewed source audio/manifest to populate the catalog; no fake learning audio or automatic production curriculum was published. Enable Azure only after region/key setup and a real-speech pilot. PostgreSQL storage increases backup/WAL footprint; the guide provides capacity estimates and future cloud migration boundaries.

Final artifact is the standard application build; no reference artifact is intended for deployment.
