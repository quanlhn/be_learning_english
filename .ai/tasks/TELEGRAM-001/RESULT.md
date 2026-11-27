# TELEGRAM-001 — kết quả triển khai

Hoàn tất backend luồng 05 ngày 2026-11-20. [Traceability SRS](REQUIREMENT.md), [PLAN](PLAN.md), [API](API.md), [ADR](../../decisions/0005-telegram-webhook-deliveries-and-openapi.md).

## Bàn giao

- [Một file Swagger/OpenAPI 3.1](../../../docs/swagger.json): **45 thao tác API**, gồm luồng 01–05, logout/health và 2 API reference được đánh dấu profile bắt buộc. Request body/parameter/header, response thành công và lỗi đều có ví dụ; 204 có mô tả body rỗng. Schema nested DTO có tên riêng để không ghi đè giữa module. File xuất từ Springdoc thực tế, không chép tay danh sách route.
- [Hướng dẫn kết nối Telegram](../../../docs/TELEGRAM-SETUP.md): BotFather/token/env, HTTPS setWebhook/getWebhookInfo, mã liên kết một lần, lịch theo múi giờ, pause/unlink, cú pháp các dạng câu và test, lịch sử/review, audio và xử lý lỗi provider. Không chứa credentials thật.
- Liên kết private chat với account bằng mã ngẫu nhiên 256-bit, hash SHA-256 trong DB, hết hạn mặc định 10 phút, dùng một lần/thu hồi khi xin mới. Một Telegram identity chỉ gắn một account; generation bảo vệ reply của liên kết cũ.
- Một lịch/account: weekday, phút, IANA timezone, kỹ năng/cấp độ, Học mới hoặc Ôn tập, 1 hoặc 3–5 câu. Lưu nextRunAt; chọn nội dung chưa trả trên web/chưa gửi Telegram hoặc due theo lịch chung/biến thể. Không đủ nội dung lưu skip reason; không gửi test thiếu. Pause/unlink chặn lượt mới và hủy tin đề chưa claim.
- Durable delivery/outgoing/update receipt; câu được chốt ID phiên bản, reply bài cũ chấm đúng bài cũ. Kiểm tra toàn bộ cú pháp/đáp án trước khi ghi, cho sửa test thiếu/lặp câu. Chỉ lần nộp hợp lệ đầu chấm; webhook lặp không tăng kết quả/history. Wrong Telegram gộp cùng knowledge vào review; correct review hẹn lại theo lịch dùng chung.
- Worker claim/HTTP/ack tách transaction; retry 429 theo retry_after, tối đa 5 lần. Mất ACK/crash khi gửi thành UNCERTAIN, không gửi lại mù. Đề văn bản dài chia Unicode-safe; HTTPS MP3/M4A gửi sendAudio, lỗi audio không làm mất đề đã gửi.

## Files và compatibility

| Files | Thay đổi |
|---|---|
| [telegram](../../../src/main/java/com/learningenglish/telegram) | Browser/webhook controller, settings/link/schedule/delivery/queue/update entities/repositories, transactional orchestration, format/parser/time/provider/worker, properties/security |
| [V7](../../../src/main/resources/db/migration/V7__create_telegram_integration.sql) | Additive Telegram schema/constraints/indexes/guard; **V1–V6 và Java V5 không sửa** |
| [documentation](../../../src/main/java/com/learningenglish/documentation) | Complete API examples/statuses/errors and explicit export from real Springdoc routes |
| [QuestionBank](../../../src/main/java/com/learningenglish/learning/QuestionBank.java), [repository](../../../src/main/java/com/learningenglish/learning/QuestionVersionRepository.java), [ReviewInboxService](../../../src/main/java/com/learningenglish/review/ReviewInboxService.java) | Narrow new-content/due/variant and trusted grading/history/scheduling contracts; no foreign repository access |
| Existing learning/review/match DTOs, account OpenAPI config/advice | Unique schema names; webhook excluded from browser CSRF docs; shared safe domain errors include Telegram |
| [application.yml](../../../src/main/resources/application.yml), [.env.example](../../../.env.example) | Telegram disabled by default; token/username/secret supplied only via server env |
| Tests + module/root docs | New unit/integration/HTTP/contract coverage; old migration expectations advance to V7 |

Java/Spring/dependencies/POM unchanged. Browser session/CSRF unchanged. Only exact POST webhook has a new stateless constant-time secret chain; no blanket /api/telegram exception. No production curriculum seed, public account/chat ID leakage, raw webhook/answer/provider URL logs, deployment or Git commit. Initial Git baseline was clean and is recorded in `.ai/generated/TELEGRAM-001-base-commit.txt`.

## Kiểm thử đã chạy

| Lệnh thực tế | Kết quả |
|---|---|
| `mvn -B -ntp '-Dmaven.repo.local=.ai/generated/m2' -Preference '-Dopenapi.export=docs/swagger.json' clean verify` | **BUILD SUCCESS, 140 tests** = 49 unit + 91 integration; 0 failures/errors/skipped; 01:03 min |
| `mvn -B -ntp '-Dmaven.repo.local=.ai/generated/m2' clean verify` | **BUILD SUCCESS, 132 tests** = 47 unit + 85 integration; 0 failures/errors/skipped; 48.896s |

Logs `.ai/generated/telegram-reference-build.log`, `telegram-standard-build.log`; reference reports saved in `telegram-final-reference-reports`, current target Surefire/Failsafe reports are standard. Compared with prior 104/112, this task adds **28 tests**. Test classes and acceptance evidence:

- TelegramTimesTest: weekdays/strict next slot, Vietnam timezone, DST gap/overlap, bad count/time/zone, redacted configuration.
- TelegramFormatTest: choice/text, complete numbered tests, duplicate/missing detection, all scored interaction syntax through reviewed grader, no prompt key/transcript leak, Unicode chunks.
- TelegramHttpGatewayTest: provider message ID/method allowlist, 429 and ambiguous exception redaction; no live Telegram calls.
- TelegramFlowIT (15): hashed token expiry/reuse/replacement/conflict/private-only, exact secret/CSRF/ownership, schedule/pause/unlink, pinned late reply, incomplete test retry, web/Telegram aggregation and shared due, skip/variant/unavailable content, concurrent tick/webhook dedup, rollback after real history write, retries/uncertain claims/audio/permanent failure.
- TelegramHttpIT: real Tomcat + JDK HttpClient cookies/CSRF, account→link→secret webhook→schedule→send→grade/replay→web history/review→unlink; provider mocked, server context closed.
- QuestionBankIT: actual query excludes web-studied/reserved knowledge and collapses versions. Existing V3 upgrade/backfill now validates through V7. All flows 01–04, concurrent match/review and reference/prod-isolation regressions retained.
- OpenApiContractIT compares real MVC methods/paths to spec, checks all local refs, example fields/enums/limits, request/response coverage, correct status 201/204 and separate webhook security. Export includes optional reference; standard verify validates its own routes without overwriting the full export.

Diff/whitespace, local Markdown links, generated inventory/module memory/task summary and standard JAR isolation reviewed. Generated review evidence: `.ai/generated/telegram-change-list.json`, `telegram-test-summary.json`, `telegram-review-report.json`; exact source overrides stale docs. DTO line ending normalization only preserves existing LF, no unrelated formatting.

## Giới hạn thực tế

Không có PostgreSQL test khả dụng và không có live bot/token được cấu hình cho task. Integration/upgrade tests dùng H2 PostgreSQL mode; provider mock và HTTP nội bộ không chứng minh live Telegram delivery. Chạy dedicated PostgreSQL gate trong [TESTING](../../TESTING.md), sau đó dùng bot test theo guide trước rollout. Không chạy migration production hoặc đăng ký webhook/gửi tin thật trong phiên triển khai.

Bot API không có idempotent send key: UNCERTAIN có thể là tin đã gửi nhưng chưa lưu message ID; không tự gửi lại, cần xem vận hành riêng/slot kế tiếp. Gửi đã claim có thể hoàn tất sau pause/unlink; chưa claim bị hủy. Một DB guard cố ý giới hạn throughput cho một bot của kiến trúc hiện tại, không phải hệ thống broadcast lớn. Web session vẫn in-memory. Frontend Angular, biên soạn nội dung và hạ tầng HTTPS/provider là đầu vào triển khai riêng.

Docs đã cập nhật: module Telegram + affected platform/account/learning/review/match/reference memory; INDEX/API/DB/security/environment/testing/architecture/overview, README/setup, migration README, ADR và task docs. File SRS, task cũ và dependency versions được giữ nguyên.
