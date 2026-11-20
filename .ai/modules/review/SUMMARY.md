# Personal review sessions and schedule

Verified 2026-11-19, REVIEW-MATCH-001. Implements SRS flow 03: own due summary/inbox/source history, fixed due-item sessions, preferred approved variants, server hint tracking, wrong/assisted/independent scheduling, resume, original result replay and final summaries. Existing flow 02 inbox fields remain; non-web source lesson/submission refs can be null.

Source: src/main/java/com/learningenglish/review. V4 adds history/session/schedule fields; V5 Java migration backfills all V3-era wrong web submissions without changing counts/due dates. Shared schedule supports WEB_LESSON, QUICK_MATCH, REVIEW and trusted internal TELEGRAM events; actual bot remains flow 05.

ReviewSessionService uses public QuestionBank/AccountService contracts, not learning/account repositories. Inbox remains a separate MANDATORY transaction boundary called by learning/matches; no service injection cycle. Owner lock serializes sources, hint and answer updates. [API](../../tasks/REVIEW-MATCH-001/API.md), [RESULT](../../tasks/REVIEW-MATCH-001/RESULT.md), [FILES](FILES.md), [LOGIC](LOGIC.md), [HISTORY](HISTORY.md). Git now exists; this task leaves changes uncommitted and preserves prior flow 02 work.
