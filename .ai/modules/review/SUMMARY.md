# Personal review sessions and schedule

2026-12-23 UI-OVERHAUL-001: session summary returns `prompts` (position, prompt) and item history returns `prompt`, so clients can show the question beside the answers. [RESULT](../../tasks/UI-OVERHAUL-001/RESULT.md).

Verified 2026-11-27 ACCESS-TOKEN-001: private APIs now use Bearer access tokens; cookie/CSRF login replaced, no refresh token. Webhook Telegram keeps its server secret. Existing ownership/domain rules unchanged. [Current client guide](../../../docs/AUTHENTICATION.md), [RESULT](../../tasks/ACCESS-TOKEN-001/RESULT.md). Older notes below describe previous auth contracts.

Contract sources: [ReviewDtos](../../../src/main/java/com/learningenglish/review/ReviewDtos.java), [ReviewInboxService](../../../src/main/java/com/learningenglish/review/ReviewInboxService.java); explicit Review*/ReviewInbox* OpenAPI schema names preserve existing JSON while distinguishing other modules.

Verified 2026-11-20 TELEGRAM-001: Telegram bot is implemented in its own module. Review exposes dueItems and MANDATORY recordTelegramResult contracts: same owner lock/history/schedule, source dedup, wrong new items due now and independent/wrong review intervals. Existing web APIs unchanged; schema names explicit for Swagger. [Current evidence](../../tasks/TELEGRAM-001/RESULT.md). Historical flow 03 scope below predates the bot.

Verified 2026-11-19, REVIEW-MATCH-001. Implements SRS flow 03: own due summary/inbox/source history, fixed due-item sessions, preferred approved variants, server hint tracking, wrong/assisted/independent scheduling, resume, original result replay and final summaries. Existing flow 02 inbox fields remain; non-web source lesson/submission refs can be null.

Source: src/main/java/com/learningenglish/review. V4 adds history/session/schedule fields; V5 Java migration backfills all V3-era wrong web submissions without changing counts/due dates. Shared schedule supports WEB_LESSON, QUICK_MATCH, REVIEW and trusted internal TELEGRAM events; actual bot remains flow 05.

ReviewSessionService uses public QuestionBank/AccountService contracts, not learning/account repositories. Inbox remains a separate MANDATORY transaction boundary called by learning/matches; no service injection cycle. Owner lock serializes sources, hint and answer updates. [API](../../tasks/REVIEW-MATCH-001/API.md), [RESULT](../../tasks/REVIEW-MATCH-001/RESULT.md), [FILES](FILES.md), [LOGIC](LOGIC.md), [HISTORY](HISTORY.md). Git now exists; this task leaves changes uncommitted and preserves prior flow 02 work.
