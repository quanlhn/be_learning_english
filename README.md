# Learning English Backend

Access token hiện dùng JWT ký HS256 chứa UUID/email/roles; cấu hình JWT_SECRET bắt buộc trước khi chạy. Xem [hướng dẫn JWT](docs/AUTHENTICATION.md).

Auth cập nhật 27/11/2026: [access token](docs/AUTHENTICATION.md), không dùng session cookie/CSRF, chưa có refresh token.

Java 17 · Spring Boot 3.5.16 · Maven · PostgreSQL · JPA · Flyway.

Admin/content: [tạo admin, 15 mẫu câu hỏi cho 5 kỹ năng, duyệt và ghép bài học](docs/ADMIN-AUTHORING.md). API quản trị yêu cầu role ADMIN trong DB; bootstrap đầu tiên cần khóa server riêng, mặc định tắt. V12/V13 không tự tạo tài khoản admin.

Shadowing 01/12/2026: [nhập bài, lưu bản thu PostgreSQL và chấm phát âm Azure tùy chọn](docs/SHADOWING.md). V11 bổ sung lưu trữ riêng theo tài khoản; giữ hoạt động SELF_RECORDING không chấm đúng/sai.

[Hướng dẫn sử dụng source](docs/README.md): [chạy local](docs/LOCAL-DEVELOPMENT.md), [deploy server/Cloudflare](docs/SERVER-DEPLOYMENT.md), [mở và publish Swagger UI](docs/SWAGGER-UI.md). Trang tĩnh có sẵn tại [docs/index.html](docs/index.html), phục vụ qua HTTP theo hướng dẫn.

Backend modular monolith/package-by-feature. Đã triển khai luồng 01 tài khoản/chọn cấp độ và luồng 02 chọn khu/luyện bài, chấm điểm, tiếp tục lượt học. [API tài khoản](.ai/tasks/ACCOUNT-001/API.md), [API học](.ai/tasks/LEARNING-001/API.md), [nội dung mẫu local/test](examples/README.md). Luồng 03 bổ sung lịch ôn, lịch sử nguồn, gợi ý, phiên ôn và hẹn lại; luồng 04 có phòng mời bạn, sẵn sàng, câu hỏi chung theo giờ server, xếp hạng và lỗi sai riêng. [API luồng 03/04](.ai/tasks/REVIEW-MATCH-001/API.md), [kết quả kiểm thử](.ai/tasks/REVIEW-MATCH-001/RESULT.md). Bot Telegram thuộc luồng 05; giao diện client triển khai riêng.

Đọc [hướng dẫn chạy và sử dụng Codex](README-CODEX-SETUP.md). Cấu hình PostgreSQL bằng `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, chọn profile `local`, rồi chạy `mvn spring-boot:run`. Health: `http://127.0.0.1:8080/actuator/health`; Swagger local: `http://127.0.0.1:8080/swagger-ui/index.html`.

**Luồng 05 đã có:** liên kết Telegram bằng mã một lần, lịch Học mới/Ôn tập theo múi giờ, gửi đề/audio, chấm reply muộn theo đúng phiên bản và đồng bộ lịch ôn. Module mặc định tắt. [Hướng dẫn kết nối Telegram](docs/TELEGRAM-SETUP.md), [API luồng 05](.ai/tasks/TELEGRAM-001/API.md), [kết quả](.ai/tasks/TELEGRAM-001/RESULT.md). [Một file Swagger cho mọi API](docs/swagger.json) có ví dụ request/response/lỗi; import trực tiếp vào Swagger Editor/Postman. API reference trong file được đánh dấu chỉ có ở profile mẫu.

```powershell
# Toàn bộ ví dụ kỹ thuật và unit/integration tests, dùng H2, không cần Docker:
.\mvnw.cmd -Preference clean verify
# Bản ứng dụng chuẩn, không chứa API/schema mẫu; clean khi chuyển profile:
.\mvnw.cmd clean verify
```

API riêng tư nhận Authorization: Bearer sau đăng ký/đăng nhập; không dùng CSRF hoặc refresh token. Xem [hướng dẫn auth](docs/AUTHENTICATION.md).

Maven profile `reference` bổ sung source mẫu; Spring profile `reference` bật API mẫu ngoài prod. Không deploy JAR build với `-Preference`. [Kiến trúc](.ai/ARCHITECTURE.md), [AI index](.ai/INDEX.md), [kết quả khởi tạo và giới hạn kiểm chứng](.ai/tasks/INIT-001/RESULT.md).
