# API index — verified 2026-11-19, REVIEW-MATCH-001

2026-11-20: canonical **all API file** [docs/swagger.json](../docs/swagger.json), with request/response/error examples and optional reference labels. Flow 05 routes `/api/telegram/settings`, `/link-token`, DELETE `/link`, PUT `/schedule`, POST `/schedule/pause`, own `/deliveries`/`/{id}`, secret-authenticated POST `/webhook`. Browser mutations keep CSRF; webhook uses Telegram secret only. [API details](tasks/TELEGRAM-001/API.md), [connection guide](../docs/TELEGRAM-SETUP.md), [RESULT](tasks/TELEGRAM-001/RESULT.md).

Flow 03: GET `/api/review/summary`, existing own `/items`, `/items/{id}/history`; POST `/sessions`; GET `/sessions/continue`, `/sessions/{id}`, `/sessions/{id}/result`; POST session question `/hint` and `/responses`. Due filters, preferred approved variants, server hint state and original result/nextDue replay. Flow 04: `/api/matches/rooms` create/join/get/configuration/ready/start, current question `/answers`, final `/leaderboard` and `/me/mistakes`. All private/CSRF-protected mutations. [Full contracts/error codes](tasks/REVIEW-MATCH-001/API.md), [evidence](tasks/REVIEW-MATCH-001/RESULT.md).

Matches use REST polling with common UTC slots/deadlines and a completion sweep. No correctness/feedback/score is exposed during play. Final rows only rank/displayName/score/correctAnswers/correctTimeMillis; private mistakes never accept another player owner ID. Telegram is only an internal source/schedule contract in these flows; no bot/webhook route added.

Flow 02 private routes: GET `/api/learning/lessons` (area/level/topic/page), GET lesson metadata, POST `/lessons/{id}/attempts`, GET `/lessons/{id}/continue`, GET `/api/learning/continue`, GET `/attempts/{id}`, GET `/attempts/{id}/questions/{position}`, POST that question's `/submissions`, GET `/attempts/{id}/result`. Paths abbreviated after the common `/api/learning` prefix. Existing GET `/api/review/items` remains compatible and is extended by flow 03 above. All use session LEARNER; POST retains CSRF.

[Learning API](tasks/LEARNING-001/API.md) defines seven payload types, version/privacy/order rules, original-result retry semantics, error codes, 1-based positions and recording/media client boundaries. [Source](../src/main/java/com/learningenglish/learning/LearningController.java), [inbox](../src/main/java/com/learningenglish/review/ReviewInboxController.java), [evidence](tasks/LEARNING-001/RESULT.md).

| Method/path | Access | Contract |
|---|---|---|
| GET /api/auth/csrf | Public | {headerName,token}; refresh after authentication/logout |
| POST /api/auth/register | Public + CSRF | {email,password} -> 201/Location, {account,nextStep:SELECT_LEVEL}; auto sign in |
| POST /api/auth/login | Public + CSRF | {email,password,returnTo?} -> {account,nextStep}; configured defaults TODAY |
| POST /api/auth/logout | CSRF | 204; invalidates session/context/cookie via security filter |
| GET /api/accounts/me | LEARNER session | Own profile; no password/hash |
| PUT /api/accounts/me/learning-preferences | LEARNER + CSRF | Full replacement {defaultLevel,areaLevels}; empty map resets overrides |
| GET /api/accounts/learning-options | LEARNER session | Four levels and five study areas |
| GET /actuator/health | Public | Status only |
| GET /v3/api-docs, /swagger-ui/index.html | Public resources, local/dev/test | Disabled in base/prod |
| POST /api/reference/items | LEARNER + CSRF, reference artifact/Spring reference, outside prod | Technical example -> 201/Location |
| GET /api/reference/items/{id} | LEARNER, same reference isolation | DTO or 404 |

[Account API/client guide](tasks/ACCOUNT-001/API.md) defines validation, destinations, CSRF refresh, PUT semantics and ProblemDetail codes. Levels B1/B2/C1/C2; areas VOCABULARY/GRAMMAR/PRONUNCIATION/READING/LISTENING. B2 default + Reading C1 -> effective Reading C1, Listening B2. Telegram choice is optional client navigation; flow 05 endpoints are not implemented.

Errors: shared 400 field/message or malformed detail; account 409 EMAIL_ALREADY_REGISTERED/CONCURRENT_UPDATE and 401 INVALID_CREDENTIALS; filters 401 AUTHENTICATION_REQUIRED, 403 CSRF_INVALID/ACCESS_DENIED. No rejected values, raw credentials or SQL.

Sources: [auth](../src/main/java/com/learningenglish/account/AuthenticationController.java), [profile](../src/main/java/com/learningenglish/account/AccountController.java), [chain](../src/main/java/com/learningenglish/account/security/SecurityConfiguration.java), [OpenAPI](../src/main/java/com/learningenglish/account/AccountOpenApiConfiguration.java), [tests](../src/test/java/com/learningenglish/account/AccountFlowIT.java).
