# Hướng dẫn sử dụng source Learning English

Auth cập nhật 27/11/2026: [access token](AUTHENTICATION.md), không dùng session cookie/CSRF, chưa có refresh token.

Cập nhật 27/11/2026. Đây là backend Spring Boot cho 5 luồng: tài khoản/cấp độ, học bài, ôn tập, chơi cùng bạn và Telegram. Repository chưa có giao diện Angular cho người học. Swagger UI dùng để đọc và thử API.

## Bắt đầu theo mục tiêu

| Bạn cần | Hướng dẫn |
|---|---|
| Tạo admin, tạo/duyệt câu hỏi và xuất bản bài học qua giao diện | [Admin & biên soạn nội dung](ADMIN-AUTHORING.md) |
| Luyện shadowing, lưu bản thu PostgreSQL, nhập bài và bật chấm Azure | [Shadowing](SHADOWING.md) |
| Chạy backend và database trên máy cá nhân | [Chạy local](LOCAL-DEVELOPMENT.md) |
| Tìm nguồn từ điển Anh–Việt, dịch và nhập bài từ vựng vào database | [Dữ liệu từ vựng](VOCABULARY-DATA.md) |
| Xem schema kho từ vựng mới, nhập CSV và cách sinh câu hỏi | [Nhập kho từ vựng](VOCABULARY-IMPORT.md) |
| Chuẩn bị file CSV từ vựng mới (từ, cụm từ, collocation, thành ngữ) khi cào dữ liệu | [Quy định CSV từ vựng v1](VOCABULARY-CSV-SPEC.md) |
| Tạo câu hỏi và lesson bằng hàm/CLI, xem trước và xuất bản | [Sinh lesson từ vựng](VOCABULARY-GENERATION.md) |
| Đọc `swagger.json` bằng giao diện, thử API có Bearer token | [Swagger UI](SWAGGER-UI.md) |
| Chạy JAR trên Ubuntu, tự khởi động, có HTTPS qua Cloudflare | [Deploy server](SERVER-DEPLOYMENT.md) |
| Dùng máy Windows hiện tại làm server tại api.quanlhn.com | [Server Windows](WINDOWS-SERVER.md) |
| Demo HTTPS miễn phí bằng máy local | [Quick Tunnel](SERVER-DEPLOYMENT.md#thử-tạm-bằng-máy-cá-nhân) |
| Đưa giao diện tài liệu API lên Cloudflare Pages miễn phí | [Xuất bản Swagger UI](SWAGGER-UI.md#đưa-giao-diện-lên-cloudflare-pages) |
| Liên kết bot, đặt lịch, trả lời đề Telegram | [Telegram setup](TELEGRAM-SETUP.md) |
| Import hợp đồng API vào công cụ khác | [swagger.json](swagger.json) |

Lộ trình lần đầu: cài JDK 17 và PostgreSQL → tạo database local → export biến môi trường → chạy `spring-boot:run` → mở Swagger UI của backend → đăng ký/chọn cấp độ → nhập nội dung mẫu vào DB local → thử học/ôn/phòng đấu. Telegram có thể bật sau.

## Source nằm ở đâu

| Đường dẫn | Nội dung |
|---|---|
| [pom.xml](../pom.xml) | Java 17, Spring Boot 3.5.16, Maven; wrapper tải Maven 3.9.16 |
| [account](../src/main/java/com/learningenglish/account) | Đăng ký/đăng nhập, Bearer access token, cấp độ mặc định và override theo khu |
| [learning](../src/main/java/com/learningenglish/learning) | Danh mục bài, lượt làm, nội dung phiên bản, bộ chấm, tiếp tục/kết quả |
| [review](../src/main/java/com/learningenglish/review) | Câu sai, lịch sử nguồn, hạn ôn, phiên ôn/gợi ý và hẹn lần tiếp |
| [match](../src/main/java/com/learningenglish/match) | Phòng mời bạn, sẵn sàng, giờ server, đáp án, xếp hạng/lỗi riêng |
| [telegram](../src/main/java/com/learningenglish/telegram) | Liên kết bot, lịch gửi, webhook, hàng đợi gửi/chấm và lịch sử |
| [documentation](../src/main/java/com/learningenglish/documentation) | Bổ sung ví dụ và hợp đồng Swagger từ API thật |
| [shared](../src/main/java/com/learningenglish/shared) | Lỗi chung, Clock và JSON snapshot |
| [application*.yml](../src/main/resources) | Cấu hình base/local/dev/prod; profile test nằm trong test resources |
| [db/migration](../src/main/resources/db/migration) | Migration SQL V2/V3/V4/V6/V7/V8; [V5 Java](../src/main/java/db/migration/V5__Backfill_web_mistake_history.java) bổ sung lịch sử lỗi web cũ |
| [src/test](../src/test) | Unit/integration/HTTP/contract tests; không dùng database production |
| [src/reference](../src/reference), [src/reference-test](../src/reference-test) | Ví dụ kỹ thuật opt-in, được loại khỏi JAR chuẩn |
| [examples](../examples/README.md) | SQL mẫu chỉ nhập thủ công vào database local/test |
| [.ai/INDEX.md](../.ai/INDEX.md) | Bản đồ module, quyết định kiến trúc và kết quả task |

Một request đi qua Controller → Service → Repository → PostgreSQL. Controller trả DTO, lỗi dùng ProblemDetail. Service quản lý transaction và quyền sở hữu dữ liệu; người dùng không truyền `accountId` để xem dữ liệu của người khác. Câu hỏi đã giao và kết quả retry giữ phiên bản/snapshot gốc.

## Cấu hình và dữ liệu

- Export `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET` (Base64 của ít nhất 32 byte ngẫu nhiên; xem [hướng dẫn JWT](AUTHENTICATION.md)). [`.env.example`](../.env.example) là mẫu; Spring không tự đọc file `.env`.
- `local`: bật Swagger/OpenAPI; `prod`: tắt Swagger/OpenAPI, Bearer auth qua HTTPS và log JSON. Xem cấu hình thật trong [base](../src/main/resources/application.yml), [local](../src/main/resources/application-local.yml), [prod](../src/main/resources/application-prod.yml).
- Flyway cập nhật schema khi ứng dụng khởi động; Hibernate chỉ `validate`. Giữ nguyên migration đã áp dụng. Sao lưu và xem migration mới trước khi nâng cấp server.
- Không tự nạp giáo trình. Database mới có thể đăng ký/đăng nhập nhưng danh mục bài trống. Nội dung/audio production do người biên soạn cung cấp.
- Access token có hạn dùng/hash/revocation lưu trong DB và còn hạn sau restart nếu giữ nguyên JWT_SECRET; không có refresh token. Chạy một instance cho cấu hình server mẫu.

## Trước khi chỉnh code

Đọc [AGENTS.md](../AGENTS.md), SUMMARY của module liên quan và kiểm tra source/test. Giữ package theo feature, constructor injection, DTO/validation, transaction và các thứ tự lock đã có. Chạy `clean verify` sau thay đổi; dùng `clean` khi chuyển profile Maven. [Hướng dẫn test](../.ai/TESTING.md) ghi rõ cách kiểm chứng PostgreSQL bằng DB test riêng.

Các hướng dẫn deploy là thao tác bạn thực hiện trên môi trường của mình. Repository không tự tạo server, đăng ký Cloudflare, nạp secret hay bật bot trong quá trình build.
