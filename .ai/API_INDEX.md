# API index — verified 2026-11-27, ACCESS-TOKEN-001

2026-12-25 SPEAKING-006: /api/shadowing/library, /api/listening/sets, /api/listening/practice, /api/speech/capabilities, /api/speech/consents/{purpose}. [Result](tasks/SPEAKING-006/RESULT.md).

2026-12-24 VOCABULARY-DICTIONARY-004: GET /api/dictionary/search, /api/dictionary/entries/{id}, /api/learning/vocabulary/topics, /api/learning/vocabulary/lessons; question type MATCHING. [RESULT](tasks/VOCABULARY-DICTIONARY-004/RESULT.md).

JWT-ACCESS-001: accessToken is now HS256 JWT containing sub/email/roles and lifetime/issuer/audience/jti. Bearer header and response fields unchanged; no refresh token. [Guide](../docs/AUTHENTICATION.md).

Canonical [Swagger](../docs/swagger.json) has all routes, Vietnamese summaries/purpose/order/privacy/conditions and request/success/error examples. [Auth guide](../docs/AUTHENTICATION.md) documents the new Bearer contract.

- Public POST /api/auth/register (201) and /login (200): account/nextStep/accessToken/tokenType/expiresIn/expiresAt. No refresh token, cookie or CSRF.
- Authenticated POST /api/auth/logout: revoke current token, 204. GET /api/auth/csrf deprecated compatibility only.
- /api/accounts: own profile/options/preferences; UUID from token.
- /api/learning: catalog/lesson/start/continue/attempt/question/submission/result, owned immutable assignments and idempotent responses.
- /api/review: own items/history/summary/sessions/hints/responses/results, shared schedule and replay semantics.
- /api/matches/rooms: create/join/config/ready/start/shared timeline/answer/leaderboard/own mistakes; member/host and deadline guards.
- /api/telegram: own settings/link/schedule/pause/history/statistics. Exact POST webhook uses separate Telegram secret; no Bearer required there.
- GET /actuator/health public. Local Swagger/docs public resources, disabled base/prod.
- Optional /api/reference/items: technical example only with reference artifact/profile outside prod; Bearer required.

All private API calls use Authorization: Bearer. Invalid/expired/revoked token 401 AUTHENTICATION_REQUIRED. Existing business 400/404/409/403 and ownership/privacy remain unchanged. [RESULT](tasks/ACCESS-TOKEN-001/RESULT.md).
