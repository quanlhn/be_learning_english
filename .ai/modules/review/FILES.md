# Review file map — verified 2026-11-19

Source root src/main/java/com/learningenglish/review:
- ReviewItem/Repository: unique owner+knowledge schedule, wrong count/streak, last source and due filters.
- ReviewHistory/Repository: append-only source/event/version/outcome/time/payload/nextDue history with dedup.
- MistakeSource, ReviewSource: trusted source contract; compatible web constructor retained.
- ReviewInboxService/Controller: source dedup/upsert, own paged inbox, due summary/history; dueItems and MANDATORY recordTelegramResult trusted bot contracts with owner lock and shared scheduling.
- ReviewSession/Entry/Response and repositories: fixed ordered item/version selection, server hint state, original response snapshots.
- ReviewSessionService, ReviewController, ReviewDtos: private start/continue/question/hint/submit/result endpoints and DTO mapping.
- ReviewSchedulingProperties/Configuration/ReviewSchedulePolicy/ReviewOutcome: validated delays, capped streak growth and three outcomes.
- SQL V4 and src/main/java/db/migration/V5__Backfill_web_mistake_history.java: additive upgrade/backfill. V1–V3 unchanged.
- Shared SnapshotJson/TimeConfiguration and learning QuestionBank provide narrow reused infrastructure/content boundaries.

Tests: ReviewFlowIT, ReviewSchedulePolicyTest, ReviewHistoryMigrationIT, MatchFlowIT, QuestionBankIT and native ReviewMatchHttpIT; legacy learning rollback/privacy tests remain enabled. [RESULT](../../tasks/REVIEW-MATCH-001/RESULT.md).
