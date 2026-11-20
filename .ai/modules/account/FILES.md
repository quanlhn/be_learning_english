# Account file map

LEARNING-001 adds AccountRepository.findForLearningWrite (PESSIMISTIC_WRITE) and AccountService.lockProfileForLearningWrite (transaction joins caller, returns profile DTO). Learning/review call only this public service contract, not account persistence. AccountFlowIT's Flyway assertion advances to V3; auth/profile semantics remain unchanged. [Evidence](../../tasks/LEARNING-001/RESULT.md).

Verified 2026-11-19. Java files below live in `src/main/java/com/learningenglish/account/` unless specified.

| Files | Responsibility | Evidence |
|---|---|---|
| `AuthenticationController`, `AuthenticationResponse`, `RegistrationRequest`, `LoginRequest`, `NavigationTarget` | CSRF endpoint, register/login JSON, safe destinations, redacted credential DTOs | AccountFlowIT |
| `AccountController`, `LearningPreferencesRequest`, `LearningOptionsResponse`, `AccountResponse` | Own profile, supported enum choices, atomic preference replacement, DTO-only API | AC tests, ownership/validation tests |
| `Account`, `AccountRepository` | UUID identity, normalized email/hash/default, element-collection overrides, optimistic version | DB uniqueness and stale-update integration tests |
| `AccountMapper`, `EnglishLevel`, `StudyArea`, `EmailAddress` | Effective level fallback and explicit normalization/allowed values | Service/flow tests |
| `AccountService` | Registration hash/uniqueness race, read/write transactions, UserDetailsService with UUID principal | AccountServiceTest, AccountFlowIT |
| `AccountExceptionHandler`, `EmailAlreadyRegisteredException` | Safe 409 duplicate/concurrency and generic 401 login error | Negative flow tests |
| `AccountOpenApiConfiguration` | Filter-based logout API + CSRF header documentation | OpenAPI integration assertion |
| `security/SecurityConfiguration` | Encoder/provider/CSRF/context/session beans and endpoint access rules | Real filter chain integration tests |
| `security/SessionAuthenticator`, `security/SecurityProblemHandler` | Session rotation/CSRF clearing/context save and filter ProblemDetail | Actual CSRF handshake and logout/ownership tests |
| `src/main/resources/db/migration/V2__create_accounts_and_learning_preferences.sql` | Account + per-area tables/checks/unique/FK | Flyway/Hibernate + SQL uniqueness tests |
| `src/main/resources/application.yml`, `application-prod.yml` | Idle/cookie policy, Secure prod cookie, privacy-oriented logging | Startup/configuration review |
| `src/test/java/com/learningenglish/account/AccountServiceTest.java`, `AccountFlowIT.java` | Unit + real MVC/filter/persistence integration | [RESULT](../../tasks/ACCOUNT-001/RESULT.md) |

Related modified smoke/reference tests include authenticated learner context and CSRF; main dependency additions are in `pom.xml`. No reference runtime source was changed.
