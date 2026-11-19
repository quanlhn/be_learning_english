# Architecture — verified 2026-11-19

One deployable Maven application, package by feature under `com.learningenglish`. Add real domains as sibling packages when requested; do not introduce services, modules or interfaces speculatively.

```text
HTTP -> Controller -> Service -> Repository -> PostgreSQL
          DTO       Mapper       Entity
                shared.error -> ProblemDetail
```

Controllers validate request DTOs and map HTTP semantics. Services coordinate use cases and own transactions. Repositories extend Spring Data interfaces. Mappers translate entities within service transaction boundaries. Entities never form the public API. A feature may depend on `shared`, but `shared` must not depend on feature implementations; cross-feature calls should use a deliberate service contract, not another module's repository.

Use concrete services until multiple implementations justify an interface. No generic base controller/entity/response framework. Success responses use typed DTOs; errors use Spring `ProblemDetail`. [Reference implementation](../src/reference/java/com/learningenglish/reference) demonstrates all layers. [Central errors](../src/main/java/com/learningenglish/shared/error/ApiExceptionHandler.java) handles validation, malformed input and missing resources.

Example isolation: [pom profile](../pom.xml) adds reference code/resources/tests only with `-Preference`. Production packaging is `mvn clean verify` without that profile. Reference beans have `@Profile("reference & !prod")`; normal artifact contains no reference entities or migrations. Profile guards are additional protection, not a substitute for the production packaging rule. See [ADR](decisions/0001-bootstrap.md).

Open-in-view is disabled. Hibernate validates schema; Flyway owns DDL. [Account](modules/account/SUMMARY.md) implements flow 01, including session/CSRF boundary, own-profile APIs, enum preferences and optimistic version. `shared` does not depend on account implementations. Cross-feature code should use a deliberate service contract, not account repositories. External effects/messaging/caches and other SRS flows remain outside scope. [ADR 0002](decisions/0002-account-session-and-levels.md).
