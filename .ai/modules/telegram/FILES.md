# Telegram files — updated 2026-12-24

All Java names below are in `src/main/java/com/learningenglish/telegram`.

| Files | Responsibility / evidence |
|---|---|
| TelegramProperties, TelegramWebhookSecurity | Disabled default, secret validation/redaction and exact stateless POST secret filter; gateway/security tests |
| TelegramController, TelegramWebhookController, TelegramDtos | Explicit owner API and snake_case Update, safe result/history DTOs; MVC/HTTP/Swagger tests |
| TelegramLink, TelegramLinkToken, TelegramSchedule, TelegramTimes | Binding generation, one-use hash/expiry, weekly IANA/DST schedule; times/flow tests |
| TelegramDelivery, TelegramOutgoing, TelegramUpdateReceipt, TelegramGuard, TelegramRepositories | Pinned assignments/results/slots, durable send queue, webhook dedup/serialization; real JPA integration |
| TelegramService | Links, schedule, lesson selection (scheduled and requested), repeats, history, statistics |
| TelegramQueue | Outgoing rows: add, claim, acknowledge, retry order, cancel, delivery status |
| TelegramUpdateService | Webhook updates: linking, commands, typed answers, taps, one-time grading |
| TelegramFormat, TelegramHtml, TelegramMessage | Vietnamese texts and buttons, escaping/splitting, stored payload with old plain rows |
| TelegramAnswers, TelegramCommand, TelegramChatter, TelegramStats | Typed answer syntax, command and option parsing, small talk, streak and weekly totals |
| TelegramGateway, TelegramHttpGateway, TelegramWorker | Fixed HTTPS provider, bounded no-network-TX worker, explicit retry/uncertainty; gateway/outgoing tests |
| `src/main/resources/db/migration/V7__create_telegram_integration.sql` | Additive Telegram schema/uniqueness/checks/indexes; Flyway/Hibernate and V3 upgrade regression |
| `src/test/java/com/learningenglish/telegram` | TelegramAnswersTest, TelegramFormatTest, TelegramTimesTest, TelegramHttpGatewayTest; TelegramFlowIT (schedule, queue), TelegramInteractionIT (buttons, commands, statistics), TelegramReliabilityIT (lost messages, outages, stray text, repeated reviews), helpers in TelegramBotSupport, TelegramHttpIT |

API rendering examples live in `documentation/ApiDocumentationConfiguration` and `ApiExampleValues`; schema naming on existing DTO records is documentation-only. [Swagger](../../../docs/swagger.json), [RESULT](../../tasks/TELEGRAM-001/RESULT.md).
