# Quick matches

2026-12-23 UI-OVERHAUL-001: `POST /api/matches/rooms/{id}/leave` lets a member leave a waiting room; the host role passes to another member. [RESULT](../../tasks/UI-OVERHAUL-001/RESULT.md).

Verified 2026-11-27 ACCESS-TOKEN-001: private APIs now use Bearer access tokens; cookie/CSRF login replaced, no refresh token. Webhook Telegram keeps its server secret. Existing ownership/domain rules unchanged. [Current client guide](../../../docs/AUTHENTICATION.md), [RESULT](../../tasks/ACCESS-TOKEN-001/RESULT.md). Older notes below describe previous auth contracts.

Contract source: [MatchDtos](../../../src/main/java/com/learningenglish/match/MatchDtos.java); explicit Match* schema names keep common room/leaderboard and own-result shapes distinct in Swagger without changing runtime JSON.

Verified 2026-11-20 TELEGRAM-001: match runtime unchanged; DTO schema names made explicit to avoid collisions with review/Telegram in consolidated Swagger. Regression evidence: [RESULT](../../tasks/TELEGRAM-001/RESULT.md).

Verified 2026-11-19, REVIEW-MATCH-001. Implements SRS flow 04 backend: host configuration, invite/join/reconnect, readiness, fixed common question timeline, safe answer receipts, final ranking and own mistakes. Session LEARNER/CSRF inherited; no new public route or dependency. REST polling with serverTime/deadline, plus background completion sweep.

Source: `src/main/java/com/learningenglish/match`, main [V6](../../../src/main/resources/db/migration/V6__create_quick_matches.sql). Uses QuestionBank content-only contract and ReviewInboxService mistake contract, not other modules' repositories. Lock order existing room -> all owner UUIDs sorted on finalize; create replay never locks an existing room under its owner lock.

Tests: MatchRankingTest, MatchFlowIT, QuestionBankIT and ReviewMatchHttpIT. [API](../../tasks/REVIEW-MATCH-001/API.md), [requirements](../../tasks/REVIEW-MATCH-001/REQUIREMENT.md), [RESULT](../../tasks/REVIEW-MATCH-001/RESULT.md), [FILES](FILES.md), [LOGIC](LOGIC.md), [HISTORY](HISTORY.md). Working tree has pre-existing flow 02 changes; no commit/deployment/production DB operation performed.
