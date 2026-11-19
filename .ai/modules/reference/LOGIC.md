# Reference flows — verified 2026-11-19

ACCOUNT-001: example APIs now require authenticated LEARNER and CSRF for writes. Reference tests use these real filters; no anonymous permission/CSRF exclusion was added. Their V1 remains immutable and is tested alongside main account V2. [Current results](../../tasks/ACCOUNT-001/RESULT.md).

Create: controller validates `name` (@NotBlank, max 120 before trimming), service starts write transaction, mapper strips edges, repository inserts identity-generated row, mapper creates DTO before transaction closes; controller returns 201 and Location. Duplicate names allowed; no idempotency contract or external effects.

Read: read-only transaction -> repository findById -> DTO or `ResourceNotFoundException`; shared advice renders fixed 404 detail. Malformed body/ID and constraint failures render 400. Entities never escape into HTTP responses.

Repository/controller/service/mapper require `reference & !prod`. Main build excludes the example at the source/resource level; Spring guard additionally disables beans with prod active. Example schema migration runs only in the opt-in reference environment. Do not use a reference artifact/database as the production application.

Examples/tests: `ReferenceItemServiceTest` (trim/persistence and missing result), `ReferenceItemIT` (real SQL, API errors, migration, OpenAPI), `ProductionIsolationIT` (demo/docs disabled under prod). No update/delete/list business requirements are assumed.
