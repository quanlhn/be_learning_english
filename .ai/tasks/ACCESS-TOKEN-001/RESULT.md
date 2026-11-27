# ACCESS-TOKEN-001 — access token và Swagger

Hoàn tất 2026-11-27. User cho phép thay cơ chế session bằng access token và yêu cầu mô tả rõ từng API. [PLAN](PLAN.md), [ADR](../../decisions/0006-opaque-access-tokens.md), [hướng dẫn client](../../../docs/AUTHENTICATION.md), [Swagger](../../../docs/swagger.json).

## Thay đổi

- Register 201/login 200 trả account/nextStep + accessToken/tokenType=Bearer/expiresIn giây/expiresAt UTC, Cache-Control no-store. Mặc định 1 giờ; ACCESS_TOKEN_TTL cấu hình 1 giây–7 ngày. Không refresh token, JWT hoặc dependency mới.
- Token ngẫu nhiên 256-bit, DB chỉ lưu SHA-256 hash/owner/hạn dùng/revoked. Register + cấp token cùng transaction. Mỗi login có token độc lập; logout thu hồi chính token đang gửi. Token còn hạn sống qua restart.
- Private APIs nhận Authorization Bearer. Stateless/NullSecurityContextRepository, không session cookie/HTTP Basic/query-token fallback, không cần CSRF. Session đã đăng nhập kiểu cũ không còn cấp quyền. Header cũ/hỏng không ngăn credential login hợp lệ.
- Exact Telegram webhook vẫn dùng server secret riêng; owner/host/privacy/grading/lock order các module không đổi.
- GET csrf còn dưới dạng deprecated compatibility endpoint, không tạo session hay cấp access token. Client mới bỏ qua và đăng nhập trực tiếp.
- V8 thêm bảng account_access_token/index; V1–V7 và Java V5 không sửa. Chưa chạy migration production.
- Swagger vẫn 45 thao tác, có bearerAuth/metadata mới, ví dụ và mô tả tiếng Việt đầy đủ cho từng API: mục đích, trình tự, điều kiện, quyền sở hữu, retry, kết quả và lỗi. Logout chuyển thành MVC endpoint 204. Legacy SessionAuthenticator và AccountOpenApiConfiguration được thay thế/xóa.

## Files chính

[AccessTokenService](../../../src/main/java/com/learningenglish/account/security/AccessTokenService.java), [filter](../../../src/main/java/com/learningenglish/account/security/AccessTokenFilter.java), entity/repository, [security chain](../../../src/main/java/com/learningenglish/account/security/SecurityConfiguration.java), [controller](../../../src/main/java/com/learningenglish/account/AuthenticationController.java), [response](../../../src/main/java/com/learningenglish/account/AuthenticationResponse.java), [V8](../../../src/main/resources/db/migration/V8__create_access_tokens.sql), [mô tả API](../../../src/main/java/com/learningenglish/documentation/ApiOperationDescriptions.java), OpenAPI customizer/examples, controller security annotations và cấu hình env.

Đã cập nhật HTTP/MVC/contract tests, module memory, AGENTS/README và hướng dẫn local/server/Swagger/Telegram. Giữ phần hướng dẫn vận hành có sẵn chưa commit từ task trước; chỉ điều chỉnh nội dung liên quan auth. Không commit/deploy hoặc thay dependency/framework.

## Kiểm thử thực tế

| Lệnh | Kết quả |
|---|---|
| `mvn -B -ntp '-Dmaven.repo.local=.ai/generated/m2' -Preference '-Dopenapi.export=docs/swagger.json' clean verify` | BUILD SUCCESS — **144 tests**: 51 unit + 93 integration; 0 failure/error/skip; 01:45 min |
| `mvn -B -ntp '-Dmaven.repo.local=.ai/generated/m2' clean verify` | BUILD SUCCESS — **136 tests**: 49 unit + 87 integration; 0 failure/error/skip; 01:44 min |

Logs `.ai/generated/access-token-reference.log`, `access-token-standard.log`. Reference XML saved in `access-token-reference-reports`; current target reports are standard. Standard JAR excludes reference. No functional source change after these runs; only unused imports/docs/line-ending normalization reviewed afterward.

Account tests preserve validation/password hash/ownership/preferences/stale write and now cover hash-only storage, no session/cookie, malformed/expired/revoked/missing token, independent logins/logout, stale header on login, no-store response, no refresh field, and rejection of authenticated legacy sessions/query tokens. AccessTokenTest covers exact expiry boundary/revocation/hash/redacted representation.

Native HTTP learning/match/review/Telegram tests now carry real issued Bearer tokens, preserving business assertions. Telegram provider remains mocked. Contract test checks every route, meaningful description length, no CSRF header parameters, explicit status/schema examples, Bearer and independent webhook scheme. V3 backfill upgrade now validates through V8. Older missing-CSRF negative cases became unauthenticated-negative cases; authorized mutations without CSRF are tested.

## Review và giới hạn

Đã kiểm tra Git diff/whitespace, refs/local documentation links, JSON descriptions/security/examples, unit/integration XML and JAR isolation. Swagger newline normalized to LF only; JSON semantics remain those exported from source. Evidence `.ai/generated/access-token-review.json`.

Tests dùng H2 PostgreSQL mode; chưa kiểm chứng V8 trên PostgreSQL thật, không gọi bot/production/cloud. Các thống kê test cũ trong task lịch sử không phải kết quả của lần thay đổi này. Token là opaque cần DB lookup, không phải JWT để client decode. Client cũ phải login lại và chuyển từ cookie/CSRF sang Authorization; chưa có refresh nên hết hạn phải login lại. CORS vẫn giữ chính sách hiện có.
