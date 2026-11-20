# Platform behavior

Startup loads environment YAML, obtains datasource, applies/validates Flyway and validates JPA. Missing DB_* fails. Main V2/V3 create account/learning/inbox; V4 review history/sessions, Java V5 backfills old web mistakes, V6 match schema. Reference V1 remains optional. Shared TimeConfiguration supplies UTC Clock and scheduling; MatchDeadlineJob is conditional and uses transactional match service. SnapshotJson persists original responses for replay without feature dependencies.

Only `/actuator/health` is exposed via Actuator, with no component details. OpenAPI/Swagger are enabled for local/dev/test, disabled for base/prod. JSON logs are selected in dev/prod without logging request bodies.

High-priority `ApiExceptionHandler` must run before Boot's ProblemDetails handler so constraint failures have the documented errors array. It returns safe 400 details and fixed missing-resource 404 messages; rejected field values are excluded. Unknown framework errors use Boot handling with messages/stack traces suppressed by configuration.

Account module supplies session/CSRF authentication. ApplicationIT uses an authenticated learner to prove missing demo paths. Session timeout 30 minutes, HttpOnly/Lax, Secure in prod. No events or external side effects. [Patterns](../../patterns/exception.md), [ApplicationIT](../../../src/test/java/com/learningenglish/ApplicationIT.java). Verified 2026-11-19.
