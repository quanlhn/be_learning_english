# Reference technical example

Verified 2026-11-27 ACCESS-TOKEN-001: private APIs now use Bearer access tokens; cookie/CSRF login replaced, no refresh token. Webhook Telegram keeps its server secret. Existing ownership/domain rules unchanged. [Current client guide](../../../docs/AUTHENTICATION.md), [RESULT](../../tasks/ACCESS-TOKEN-001/RESULT.md). Older notes below describe previous auth contracts.

Verified 2026-11-20 TELEGRAM-001: integration assertion advances to V7; runtime/schema V1 unchanged. Consolidated Swagger includes optional reference routes with required profiles explicitly labelled. [Current evidence](../../tasks/TELEGRAM-001/RESULT.md).

Current verification 2026-11-19, REVIEW-MATCH-001: ReferenceItemIT now expects main migration V6, with unchanged reference V1 and runtime code. All 112 tests with reference passed. [Current evidence](../../tasks/REVIEW-MATCH-001/RESULT.md). Earlier notes below describe previous tasks.

Verified 2026-11-19, ACCOUNT-001; no Git commit. A fictitious item illustrates HTTP DTO/validation -> transactional service -> JPA repository/entity, mapping and safe errors. It is not an English-learning feature. Example endpoints now require session LEARNER and CSRF for mutation; their source/profile isolation is unchanged. Tests authenticate without disabling filters; migration checks allow main V2/V3 plus reference V1; LEARNING-001 only advances the test's current-version assertion to 3. [Current evidence](../../tasks/ACCOUNT-001/RESULT.md).

Source roots: `src/reference/java/com/learningenglish/reference`, `src/reference/resources`; tests `src/reference-test/java/com/learningenglish/reference`. Maven `-Preference` includes these roots, Spring `reference` enables beans outside prod. Normal clean build contains none of them. Use a separate disposable database.

API: create nonblank name up to 120 characters (trim edges) and find by generated ID. Dependencies: platform error handling, Spring MVC/JPA/Validation. Test infrastructure: H2 or explicit dedicated PostgreSQL configuration. [FILES](FILES.md), [LOGIC](LOGIC.md), [history](HISTORY.md), [results](../../tasks/INIT-001/RESULT.md).
