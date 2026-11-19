# Dependencies — verified 2026-11-19

Source of truth: [pom.xml](../pom.xml). Java target 17; Maven wrapper 3.9.16. Spring Boot parent/BOM 3.5.16 manages Spring MVC, JPA/Hibernate, Jakarta Validation, Actuator, PostgreSQL driver, Flyway core/PostgreSQL extension, JUnit 5, Mockito, Surefire and Failsafe. Do not pin transitive versions independently without a specific need.

Explicit dependency: `springdoc-openapi-starter-webmvc-ui:2.10.0`, compatible with Boot 3.5 per the [official matrix](https://springdoc.org/v2/#what-is-the-compatibility-matrix-of-springdoc-openapi-with-spring-boot). H2 has **test scope only**. Reference profile uses `build-helper-maven-plugin:3.6.1` to isolate example source/resources/test roots.

The [official requirements](https://docs.spring.io/spring-boot/3.5/system-requirements.html) support Java 17–25 and Maven 3.6.3+. Initializr currently offers Boot 4.x only. Official scaffold and script-only wrapper were obtained from `start.spring.io` using Boot 4.1.2, then dependencies/parent adapted deliberately to stable Boot 3.5.16 to satisfy the requested JUnit 5 test stack. Wrapper distribution pinned to installed stable Maven 3.9.16. Download evidence remains in ignored `.ai/generated/`.

ACCOUNT-001 adds `spring-boot-starter-security` and test-scoped `spring-security-test`, managed by the existing Boot BOM (Security 6.5.11 resolved). No runtime/framework upgrade. No Redis, queue, search engine, cloud SDK or container framework. Compatibility is established by dependency resolution/build/test outcomes in [bootstrap RESULT](tasks/INIT-001/RESULT.md) and [account RESULT](tasks/ACCOUNT-001/RESULT.md), not just the matrix. Future upgrades require authorization.
