# Learning English Backend

Java 17 · Spring Boot 3.5.16 · Maven · PostgreSQL · JPA · Flyway.

Nền tảng backend mới, kiến trúc modular monolith/package-by-feature. Đã triển khai luồng 01: tài khoản và chọn cấp độ. [API/tích hợp Angular](.ai/tasks/ACCOUNT-001/API.md), [kết quả](.ai/tasks/ACCOUNT-001/RESULT.md). Các luồng học/ôn/chơi/Telegram triển khai riêng.

Đọc [hướng dẫn chạy và sử dụng Codex](README-CODEX-SETUP.md). Cấu hình PostgreSQL bằng `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, chọn profile `local`, rồi chạy `mvn spring-boot:run`. Health: `http://127.0.0.1:8080/actuator/health`; Swagger local: `http://127.0.0.1:8080/swagger-ui/index.html`.

```powershell
# Toàn bộ ví dụ kỹ thuật và unit/integration tests, dùng H2, không cần Docker:
.\mvnw.cmd -Preference clean verify
# Bản ứng dụng chuẩn, không chứa API/schema mẫu; clean khi chuyển profile:
.\mvnw.cmd clean verify
```

API riêng tư yêu cầu session LEARNER; POST/PUT cần CSRF. Bắt đầu từ GET `/api/auth/csrf`, đăng ký/đăng nhập rồi lấy lại token; xem API guide.

Maven profile `reference` bổ sung source mẫu; Spring profile `reference` bật API mẫu ngoài prod. Không deploy JAR build với `-Preference`. [Kiến trúc](.ai/ARCHITECTURE.md), [AI index](.ai/INDEX.md), [kết quả khởi tạo và giới hạn kiểm chứng](.ai/tasks/INIT-001/RESULT.md).
