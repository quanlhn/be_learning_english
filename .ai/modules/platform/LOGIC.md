# Platform behavior

Startup loads environment-specific YAML, obtains the configured datasource, applies/validates Flyway migrations and validates JPA mappings. Missing DB_* fails rather than using a secret default. Main V2 creates account/preferences schema; reference V1 belongs only to the optional example.

Only `/actuator/health` is exposed via Actuator, with no component details. OpenAPI/Swagger are enabled for local/dev/test, disabled for base/prod. JSON logs are selected in dev/prod without logging request bodies.

High-priority `ApiExceptionHandler` must run before Boot's ProblemDetails handler so constraint failures have the documented errors array. It returns safe 400 details and fixed missing-resource 404 messages; rejected field values are excluded. Unknown framework errors use Boot handling with messages/stack traces suppressed by configuration.

Account module supplies session/CSRF authentication. ApplicationIT uses an authenticated learner to prove missing demo paths. Session timeout 30 minutes, HttpOnly/Lax, Secure in prod. No events or external side effects. [Patterns](../../patterns/exception.md), [ApplicationIT](../../../src/test/java/com/learningenglish/ApplicationIT.java). Verified 2026-11-19.
