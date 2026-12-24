# Account and learning preferences

2026-12-23 UI-OVERHAUL-001: V15 adds nullable `learner_account.avatar`; `PUT /api/accounts/me/avatar` accepts only the keys in AvatarKey and AccountResponse returns the current one (null until chosen). [RESULT](../../tasks/UI-OVERHAUL-001/RESULT.md).

2026-12-01 ADMIN-AUTHORING-001: V12 persists LEARNER/ADMIN roles and seeds existing accounts as LEARNER. Login/profile expose roles; JWT contains a snapshot while each request resolves current authorities from DB. Public registration cannot assign ADMIN. First admin uses default-disabled secret-protected serialized bootstrap; later admin creation requires ADMIN. [Guide](../../../docs/ADMIN-AUTHORING.md), [module](../admin-authoring/SUMMARY.md).

2026-12-01 ACCESS-TOKEN-TTL-030: default and maximum access-token lifetime are 30 days (2,592,000 seconds). Existing issued tokens retain their original expiry; ACCESS_TOKEN_TTL can override the default within 1s–30d. [Source](../../../src/main/java/com/learningenglish/account/security/AccessTokenService.java), [guide](../../../docs/AUTHENTICATION.md), [result](../../tasks/ACCESS-TOKEN-TTL-030/RESULT.md).

Verified 2026-11-27 JWT-ACCESS-001: HS256 JWT access tokens contain sub/email/roles plus iss/aud/iat/exp/jti. Required external JWT_SECRET; V8 registry preserves logout/revocation. No refresh token, new dependency or migration. [Guide](../../../docs/AUTHENTICATION.md), [RESULT](../../tasks/JWT-ACCESS-001/RESULT.md). Earlier auth notes are historical.

Verified 2026-11-27 ACCESS-TOKEN-001: private APIs now use Bearer access tokens; cookie/CSRF login replaced, no refresh token. Webhook Telegram keeps its server secret. Existing ownership/domain rules unchanged. [Current client guide](../../../docs/AUTHENTICATION.md), [RESULT](../../tasks/ACCESS-TOKEN-001/RESULT.md). Older notes below describe previous auth contracts.

Verified 2026-11-20 TELEGRAM-001: account runtime/session policy unchanged. Its OpenAPI customizer now excludes webhook CSRF and runs before full examples; tests expect latest migration V7. Telegram-specific security is isolated in its own module. [Current evidence](../../tasks/TELEGRAM-001/RESULT.md).

Current verification 2026-11-19, REVIEW-MATCH-001: account runtime/session policy unchanged; migration expectation advanced to V6. Owner-lock contract also serializes review/match inbox writes. Git is present with prior uncommitted work preserved. [Current full-suite evidence](../../tasks/REVIEW-MATCH-001/RESULT.md). Earlier verification below describes flow 01/02.

Verified 2026-11-19, LEARNING-001. Implements SRS flow 01: normalized unique email registration/login, hashed passwords, session lifecycle, own profile, default B1/B2/C1/C2 plus per-area overrides and inherited effective levels. New accounts authenticate into SELECT_LEVEL; configured login defaults to TODAY or a symbolic return destination. Telegram setup is optional client navigation; no bot/lesson/UI implementation here.

Source: `src/main/java/com/learningenglish/account` (DTO/controller/service/entity/repository/mapper/advice), `account/security` (security chain, session persistence and filter errors), main [V2 migration](../../../src/main/resources/db/migration/V2__create_accounts_and_learning_preferences.sql). Dependencies: managed Spring Security, MVC/Validation, JPA/Flyway, shared safe validation advice; no feature dependencies.

Boundary: private routes require session role LEARNER, UUID derived from principal; never accept owner ID. Session-CSRF required on mutations. Tests: `src/test/java/com/learningenglish/account/AccountServiceTest.java`, `AccountFlowIT.java`. [API and client handshake](../../tasks/ACCOUNT-001/API.md), [FILES](FILES.md), [LOGIC](LOGIC.md), [history](HISTORY.md), [account verification](../../tasks/ACCOUNT-001/RESULT.md). PostgreSQL-specific gate pending environment. Public lockProfileForLearningWrite contract keeps an owner row lock in the caller transaction for learning/review/match writes; account owns the query and callers never import its repository. Flow 01 behavior is unchanged.
