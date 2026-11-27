# JWT-ACCESS-001 — JWT chứa thông tin user

Hoàn tất 2026-11-27 theo yêu cầu user. [PLAN](PLAN.md), [ADR](../../decisions/0007-jwt-access-tokens.md), [hướng dẫn](../../../docs/AUTHENTICATION.md), [Swagger](../../../docs/swagger.json).

## Hành vi và source

- Register/login trả accessToken dạng JWT ký HS256. Payload chứa sub (UUID tài khoản), email, roles=[LEARNER], iss, aud, iat, exp, jti. Các field response/Bearer header, mặc định 1 giờ và không refresh token giữ nguyên. Không chứa password/hash, Telegram identity hoặc đáp án. Thông tin user là snapshot lúc cấp; hồ sơ mới nhất lấy qua accounts/me.
- [JwtAccessTokenCodec](../../../src/main/java/com/learningenglish/account/security/JwtAccessTokenCodec.java) dùng existing Jackson/JDK HMAC, cố định header/algorithm/type, canonical Base64URL, MAC constant-time, duplicate/trailing JSON rejection, issuer/audience/subject/role/time/type checks. Profile chỉ nhận đúng 8 claim đã công bố, không là JOSE processor tổng quát.
- [AccessTokenService](../../../src/main/java/com/learningenglish/account/security/AccessTokenService.java) cấp JWT rồi lưu hash trong V8; authenticate xác minh JWT và trạng thái token/owner trong DB. Logout tiếp tục thu hồi riêng token hiện tại, token đăng nhập khác độc lập. Không đổi schema/migration/dependency. Giữ nguyên separate Telegram secret chain và các module business/lock order.
- JWT_SECRET bắt buộc Base64 của ít nhất 32 byte ngẫu nhiên; không có runtime default. Cấu hình thiếu/sai/ngắn làm startup fail với lỗi không lộ khóa. Test fixture chỉ nằm trong src/test/resources, không vào production JAR. Thay khóa vô hiệu hóa JWT cũ; giữ khóa ổn định qua restart. Opaque token cũ cần login lại.
- [AuthenticationResponse](../../../src/main/java/com/learningenglish/account/AuthenticationResponse.java), SecurityConfiguration và documentation customizer/examples/descriptions có metadata JWT. Swagger 45 thao tác vẫn được xuất từ test contract; JWT example có signature giả, không dùng gọi API thật.
- Đã cập nhật .env.example, docs AUTHENTICATION/LOCAL-DEVELOPMENT/SERVER-DEPLOYMENT/SWAGGER-UI/README/TELEGRAM, README/setup và account/platform/security memory. Giữ các thay đổi chưa commit từ các task trước. Không commit/deploy/chạm DB production.

## Kiểm thử đã chạy

| Lệnh | Kết quả |
|---|---|
| `mvn -B -ntp '-Dmaven.repo.local=.ai/generated/m2' '-Dtest=JwtAccessTokenCodecTest,AccessTokenTest' '-Dit.test=AccountFlowIT' verify` | PASS: 10 unit + 18 integration tại thời điểm chạy focused |
| `mvn -B -ntp '-Dmaven.repo.local=.ai/generated/m2' -Preference '-Dopenapi.export=docs/swagger.json' clean verify` | BUILD SUCCESS: 153 tests = 59 unit + 94 integration; zero failure/error/skip; 01:47 min |
| `mvn -B -ntp '-Dmaven.repo.local=.ai/generated/m2' clean verify` | BUILD SUCCESS: 145 tests = 57 unit + 88 integration; zero failure/error/skip; 02:00 min |

Focused run diễn ra trước khi bổ sung registry-owner/Swagger assertions; hai full runs bao gồm thay đổi đó. Logs: .ai/generated/jwt-focused.log, jwt-reference.log, jwt-standard.log. Reference XML được giữ trong jwt-reference-reports; target hiện là standard build.

JwtAccessTokenCodecTest kiểm tra signature bằng JCA độc lập, claims user, token uniqueness, expiry boundary/future iat, wrong key, payload tampering, none/wrong algorithm/header extension, missing/invalid/duplicate claims, trailing JSON, unsupported nbf, malformed/oversized/noncanonical token, invalid key config. AccountFlowIT kiểm tra user claims thực, tampering HTTP, signed JWT thiếu registry/sai owner, hash-only storage, logout/expiry và toàn bộ account regressions. Native HTTP learning/review/match/Telegram và OpenAPI contract tiếp tục pass.

## Review và giới hạn

Đã rà source/diff; kiểm tra 45 mô tả API, JWT scheme/example, webhook security riêng, local Markdown links và whitespace; standard JAR có codec/V8, không có reference/H2/test signing key. Swagger chỉ normalize CRLF sang LF sau export. Evidence: .ai/generated/jwt-review.json. Không thay functional source sau full builds.

Tests dùng H2 PostgreSQL mode; PostgreSQL thật, bot thật, production migration và cloud deployment NOT RUN. JWT vẫn cần DB lookup để giữ revocation hiện tại. Chưa có refresh/key rotation tự động; chỉ hỗ trợ profile HS256/issuer/audience cố định của ứng dụng. Client phải cấu hình JWT_SECRET ở server trước khi chạy, giữ token kín và dùng HTTPS ở môi trường thật. Payload đọc được, không mã hóa.
