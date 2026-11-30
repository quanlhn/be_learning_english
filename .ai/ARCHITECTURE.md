# Architecture — verified 2026-11-19

2026-11-30 generation: vocabulary owns selection/run snapshots/provenance and the guarded transaction; learning owns question/lesson persistence through public LearningContentAuthoringService. Authoring requires an existing write transaction, uses codec/grader and creates append-only approved revisions after hash-reviewed publication. No HTTP/admin/security/dependency change. [Guide](../docs/VOCABULARY-GENERATION.md), [RESULT](tasks/VOCABULARY-GENERATION-001/RESULT.md).

2026-11-30 [vocabulary](modules/vocabulary/SUMMARY.md) is a separate feature for catalog/provenance and operator CSV import. Its standalone command reads/normalizes local files before a Spring JDBC/TransactionTemplate write service; starts no HTTP/JWT/worker. Its guard never participates in account/room/Telegram locking. No other feature reads this catalog yet; question generation is a proposal. [Guide](../docs/VOCABULARY-IMPORT.md), [RESULT](tasks/VOCABULARY-IMPORT-001/RESULT.md).

2026-11-27 JWT-ACCESS-001 supersedes opaque tokens: HS256 JWT carries account UUID/email/roles and standard lifetime/issuer/audience/jti claims. JWT_SECRET (Base64, at least 32 random bytes) required. V8 hash registry still enforces expiry/owner/revocation; no new migration or dependency. [Guide](../docs/AUTHENTICATION.md), [RESULT](tasks/JWT-ACCESS-001/RESULT.md). Earlier dated auth notes are historical.

2026-11-27 ACCESS-TOKEN-001: register/login return expiring opaque Bearer tokens; private APIs no longer use session/CSRF, no refresh token. Additive V8 stores token hashes/expiry/revocation, V1–V7 unchanged. [Guide](../docs/AUTHENTICATION.md), [RESULT](tasks/ACCESS-TOKEN-001/RESULT.md). Prior dated notes are historical.

2026-11-20 TELEGRAM-001 adds a package-by-feature [Telegram module](modules/telegram/SUMMARY.md). Its service uses account/content/review contracts; all short Telegram mutations take module guard -> owner. Worker persists claim, calls JDK HTTP outside transactions, then persists ACK/retry/uncertainty. No other feature acquires the Telegram guard. Exact POST webhook has a stateless secret chain; browser routes keep session/CSRF. [ADR](decisions/0005-telegram-webhook-deliveries-and-openapi.md). Central `documentation` customizers enrich real Springdoc schemas/routes and export [Swagger](../docs/swagger.json) via integration test; module DTO names are explicit to prevent schema collisions.

One deployable Maven application, package by feature under `com.learningenglish`. Add real domains as sibling packages when requested; do not introduce services, modules or interfaces speculatively.

```text
HTTP -> Controller -> Service -> Repository -> PostgreSQL
          DTO       Mapper       Entity
                shared.error -> ProblemDetail
```

Controllers validate request DTOs and map HTTP semantics. Services coordinate use cases and own transactions. Repositories extend Spring Data interfaces. Mappers translate entities within service transaction boundaries. Entities never form the public API. A feature may depend on `shared`, but `shared` must not depend on feature implementations; cross-feature calls should use a deliberate service contract, not another module's repository.

Use concrete services until multiple implementations justify an interface. No generic base controller/entity/response framework. Success responses use typed DTOs; errors use Spring `ProblemDetail`. [Reference implementation](../src/reference/java/com/learningenglish/reference) demonstrates all layers. [Central errors](../src/main/java/com/learningenglish/shared/error/ApiExceptionHandler.java) handles validation, malformed input and missing resources.

Example isolation: [pom profile](../pom.xml) adds reference code/resources/tests only with `-Preference`. Production packaging is `mvn clean verify` without that profile. Reference beans have `@Profile("reference & !prod")`; normal artifact contains no reference entities or migrations. Profile guards are additional protection, not a substitute for the production packaging rule. See [ADR](decisions/0001-bootstrap.md).

Open-in-view is disabled. Hibernate validates schema; Flyway owns DDL. [Account](modules/account/SUMMARY.md) owns flow 01/session boundary. [Learning](modules/learning/SUMMARY.md) owns flow 02 and calls public account profile/owner-lock and review-inbox contracts. Review sessions and matches consume the content-only learning QuestionBank (codec/grader/repository, no inbox dependency), avoiding circular services. [Review](modules/review/SUMMARY.md) owns aggregation/history/scheduling/sessions; [match](modules/match/SUMMARY.md) owns rooms/deadlines/results and records wrong answers through the inbox contract. No cross-feature repository access; shared never imports features.

Owner -> attempt/review session locks serialize personal writes. Existing match room -> all participant owner UUIDs sorted locks serialize finalization; room creation replay does not lock an existing room under an owner lock. Answer/progress/schedule/history writes and match finalization/inbox writes are atomic. Pinned versions and saved result JSON preserve retries. Shared UTC Clock supports deadlines and scheduled completion; REST polling exposes serverTime/deadline. [Learning ADR](decisions/0003-learning-attempts-and-reviewed-grading.md), [review/match ADR](decisions/0004-review-schedule-and-quick-matches.md). Telegram bot flow 05, media hosting and frontend remain separate scope.
