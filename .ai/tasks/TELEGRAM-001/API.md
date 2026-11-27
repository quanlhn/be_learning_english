# API luồng 05 và Swagger hợp nhất

2026-11-20. File canonical để import Swagger Editor/Postman: [docs/swagger.json](../../../docs/swagger.json). Hướng dẫn cấu hình/vận hành và body mẫu: [TELEGRAM-SETUP](../../../docs/TELEGRAM-SETUP.md). Browser APIs dùng session LEARNER; POST/PUT/DELETE giữ X-CSRF-TOKEN. Webhook có security chain riêng, chỉ POST đúng path, xác thực constant-time `X-Telegram-Bot-Api-Secret-Token`, không cookie/CSRF.

| Method | Path | Success / boundary |
|---|---|---|
| GET | `/api/telegram/settings` | 200 available/linked/botUsername/own telegramUsername/linkedAt/schedule; xem được khi module tắt |
| POST | `/api/telegram/link-token` | 201 deepLink + expiresAt, Location settings; one-time code mặc định 10m, hash lưu DB; xin mới thu hồi mã cũ |
| DELETE | `/api/telegram/link` | 204, pause/revoke/unlink/cancel unclaimed question messages; không xóa lịch sử |
| PUT | `/api/telegram/schedule` | 200 settings; full replacement một lịch/owner, weekday/time/IANA/area/level/purpose/count/enabled |
| POST | `/api/telegram/schedule/pause` | 200 settings; enabled=false,nextRunAt=null; idempotent |
| GET | `/api/telegram/deliveries?page=0&size=20` | 200 own paged history, page 0–100000, size 1–50, newest createdAt/ID first |
| GET | `/api/telegram/deliveries/{id}` | 200 own status/reason/result; other owner/unknown ->404 |
| POST | `/api/telegram/webhook` | 200 `{ok:true}` sau transaction; Telegram Update snake_case. Duplicate update ignored; unsupported/nonprivate/bot messages acknowledged without grading |

Delivery DTOs never expose chat/user IDs, link generation, token, private unsent definitions or outgoing bodies. GRADED result includes every own answer/version/feedback/expectedAnswer/nextDueAt and score; null before grading. Status PREPARED/SENT/GRADED/SKIPPED/CANCELLED/FAILED/UNCERTAIN. Reasons and network guarantees documented in setup guide.

Errors: 400 shared validation/malformed JSON; domain schedule/parser validation uses existing INVALID_ANSWER with errors.field; 401 AUTHENTICATION_REQUIRED; 403 CSRF_INVALID/ACCESS_DENIED (browser) or TELEGRAM_WEBHOOK_FORBIDDEN (webhook); 409 TELEGRAM_ALREADY_LINKED / TELEGRAM_NOT_LINKED / LEVEL_REQUIRED; 503 TELEGRAM_UNAVAILABLE when creating link/saving schedule/webhook while disabled. Unknown resources 404. Invalid bot answers produce a bot guidance message and HTTP 200 after durable processing, not a falsely graded result. Unexpected transaction failures return 5xx so Telegram can retry; processed receipt rolls back with the grade.

Swagger covers all discovered business APIs plus security-filter logout, health and optional technical reference endpoints (labelled required profiles). Every request body has named examples; GET/path/query/header examples appear in parameters and `x-request-example`. Each response status has body examples; 204 explicitly documents empty body. Submit examples cover matching choice/text/tiles/correction/evidence payloads. Error status/code are the integration contract; text depends on route/content. Never reuse the example UUID for distinct real actions; generate UUIDs and retain them for retries.

Runtime local `/v3/api-docs` and Swagger UI get the same examples. Export reproducibly from real Springdoc output:

```powershell
mvn -B -ntp -Preference '-Dopenapi.export=docs/swagger.json' clean verify
mvn -B -ntp clean verify
```

First command includes optional reference endpoints in the one standalone document; second leaves a standard artifact without reference. Test export is explicit, never a runtime DB/file write. Both commands run integration tests; `test` alone does not. Test provider is mocked, no Telegram credentials needed. [RESULT](RESULT.md).
