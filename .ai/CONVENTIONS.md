# Conventions — verified 2026-11-19

- Java 17, UTF-8, four spaces, constructor injection, no Lombok or mapping dependency. Source: [reference service](../src/reference/java/com/learningenglish/reference/ReferenceItemService.java).
- Package by feature; name types `<Feature>Controller/Service/Repository`, `<UseCase>Request`, `<Feature>Response`. Keep shared code small and proven reusable.
- Use records for immutable DTOs; Jakarta constraints at HTTP boundaries, `@Valid @RequestBody`; use explicit entity constructors plus protected JPA no-arg constructor.
- Concrete mapper component, no reflection. Map inside service transactions. Repositories expose persistence operations, not HTTP behavior.
- Read transactions `@Transactional(readOnly = true)` at service class level; override writes. Do not put transactions on controllers or hide slow I/O inside a transaction.
- Return DTO bodies, correct status codes and `Location` for creation. No universal success envelope. Central `ProblemDetail` never includes rejected values, stack traces or raw malformed body.
- No sensitive data in logs. Dev/prod ECS JSON uses Spring Boot structured logging without another logging library. No request-body logger.
- JUnit 5 + Mockito for isolated logic (`*Test` via Surefire); Spring Boot + MockMvc + real test persistence (`*IT` via Failsafe). Run `verify` to include integration tests.
- SQL is Flyway `V<version>__<description>.sql`; do not edit applied migrations. New dependencies, API breaks, auth and schema changes require authorization for that task.
- Credential DTOs redact toString and are JSON write-only; own-profile identity comes from session UUID. Retain CSRF on mutations; custom authentication rotates session/CSRF and explicitly saves context. [Security](SECURITY.md).
- No style plugin selected; review formatting in changed files, compile and inspect changes. [Patterns](patterns/README.md) link to maintained examples.
