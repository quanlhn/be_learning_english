# API index — verified 2026-11-19, ACCOUNT-001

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
