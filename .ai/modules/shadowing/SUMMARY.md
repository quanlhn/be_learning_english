# Shadowing — 2026-12-01

2026-12-25 SPEAKING-006: library and free practice without an attempt (`ShadowingLibraryService`), consent before Azure (`SpeechConsentService`, checked in `assess` and again by the worker), `SpeechController`, storage limits per account and in total. V19 relaxes `shadowing_take`: a take belongs to an attempt question, a library segment, or a sentence of the learner's own set. Own sets and sentence progress live in `src/main/java/com/learningenglish/listening`. [Result](../../tasks/SPEAKING-006/RESULT.md).

SHADOWING-001 implements segmented SELF_RECORDING exercises, immutable operator-reviewed publication, bounded PCM WAV uploads, PostgreSQL bytea storage and private recording history/playback/delete. Default retention seven days, 100 uploads/30 assessment jobs per owner per UTC day. Upload replay uses owner/request ID plus normalized payload and context.

Source: `src/main/java/com/learningenglish/shadowing`; additive V11 owns six tables. Learning owns lesson/question writes through `ShadowingContentAuthoringService`; runtime reads public LearningService.question for owner/current-question validation. Owner locks precede writes. No new dependency, cloud storage adapter, automatic production publication or migration execution.

Azure short-audio REST is disabled by default, stores normalized word/phoneme feedback separately from quiz grades. Durable CAS leases, bounded retry, expired-lease recovery, cancellation on delete/expiry, separate scheduler; no provider call in a DB transaction. RecordingStorage currently has only a PostgreSQL adapter. Optional FFmpeg accepts known container magic with forced demuxer; normal FE needs no FFmpeg.

Evidence: [guide](../../../docs/SHADOWING.md), [result](../../tasks/SHADOWING-001/RESULT.md). Standard full suite: 185 tests (77 unit + 108 integration), zero failures/errors/skips; H2 PostgreSQL mode and mocked Azure only. JAR contains V11 and no reference classes; packaged importer --check verified with a test tone.
