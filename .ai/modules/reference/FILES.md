# Reference files

All Java paths below are under `src/reference/java/com/learningenglish/reference/`.

| File | Responsibility | Tests |
|---|---|---|
| `ReferenceItemController.java` | POST 201/Location, GET 200; validates body | ReferenceItemIT, ProductionIsolationIT |
| `ReferenceItemService.java` | Write/read transaction boundaries and 404 signal | ReferenceItemServiceTest, ReferenceItemIT |
| `ReferenceItemRepository.java` | Spring Data JPA persistence | ReferenceItemIT |
| `ReferenceItem.java` | Identity ID, name varchar(120) not null | Flyway + Hibernate validation |
| `ReferenceItemRequest.java`, `ReferenceItemResponse.java` | Immutable API DTOs and input constraints | ReferenceItemIT |
| `ReferenceItemMapper.java` | Trim on creation, entity to DTO | ReferenceItemServiceTest, ReferenceItemIT |
| `src/reference/resources/application-reference.yml` | Opt-in migration location | ReferenceItemIT |
| `src/reference/resources/db/reference/V1__create_reference_item.sql` | Technical-only table | Flyway validation test |
| `src/reference-test/java/com/learningenglish/reference/*` | Unit, integration and prod isolation tests | Maven Surefire/Failsafe |

Verified 2026-11-19. No production schema/API contract.
ACCOUNT-001 changed only the reference integration tests: authenticated LEARNER, CSRF writes and current migration version 2 (main V2 + example V1). Runtime source and V1 SQL unchanged. [Results](../../tasks/ACCOUNT-001/RESULT.md).
