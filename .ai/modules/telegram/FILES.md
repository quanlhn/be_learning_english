# Telegram files — verified 2026-11-20

All Java names below are in `src/main/java/com/learningenglish/telegram`.

| Files | Responsibility / evidence |
|---|---|
| TelegramProperties, TelegramWebhookSecurity | Disabled default, secret validation/redaction and exact stateless POST secret filter; gateway/security tests |
| TelegramController, TelegramWebhookController, TelegramDtos | Explicit owner API and snake_case Update, safe result/history DTOs; MVC/HTTP/Swagger tests |
| TelegramLink, TelegramLinkToken, TelegramSchedule, TelegramTimes | Binding generation, one-use hash/expiry, weekly IANA/DST schedule; times/flow tests |
| TelegramDelivery, TelegramOutgoing, TelegramUpdateReceipt, TelegramGuard, TelegramRepositories | Pinned assignments/results/slots, durable send queue, webhook dedup/serialization; real JPA integration |
| TelegramService | Link/config/prepare/claim/ack/webhook-grade transactions and service boundaries; concurrent/rollback/late reply tests |
| TelegramFormat | All scored question syntax, complete numbered tests, Unicode-safe plain text chunks, expected answers/explanations |
| TelegramGateway, TelegramHttpGateway, TelegramWorker | Fixed HTTPS provider, bounded no-network-TX worker, explicit retry/uncertainty; gateway/outgoing tests |
| `src/main/resources/db/migration/V7__create_telegram_integration.sql` | Additive Telegram schema/uniqueness/checks/indexes; Flyway/Hibernate and V3 upgrade regression |
| `src/test/java/com/learningenglish/telegram` | Algorithm/provider, MVC/JPA/concurrency and native Tomcat tests |

API rendering examples live in `documentation/ApiDocumentationConfiguration` and `ApiExampleValues`; schema naming on existing DTO records is documentation-only. [Swagger](../../../docs/swagger.json), [RESULT](../../tasks/TELEGRAM-001/RESULT.md).
