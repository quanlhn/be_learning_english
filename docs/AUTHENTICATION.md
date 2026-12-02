# Đăng ký, đăng nhập và sử dụng access token

Cập nhật 01/12/2026. Các API riêng tư dùng `Authorization: Bearer <accessToken>`. Đăng ký/đăng nhập không cần cookie, CSRF hoặc token đầu vào. Access token là JWT ký HS256, chứa thông tin user. Chưa có refresh token.

## Nhận token

POST `/api/auth/register` với email mới/mật khẩu trả 201; POST `/api/auth/login` với tài khoản đã có trả 200:

```json
{"email":"mai@example.com","password":"YourOwnPassword123!"}
```

Response minh họa (token giả, cần lấy token thật từ lần gọi của bạn):

```json
{
  "account": {"id":"11111111-1111-4111-8111-111111111111","email":"mai@example.com","defaultLevel":null,"areaLevels":{},"effectiveLevels":{},"levelConfigured":false},
  "nextStep":"SELECT_LEVEL",
  "accessToken":"REPLACE_WITH_TOKEN_FROM_RESPONSE",
  "tokenType":"Bearer",
  "expiresIn":2592000,
  "expiresAt":"2030-02-06T13:30:00Z"
}
```

`expiresIn` tính bằng giây; `expiresAt` là UTC. Account mới cần PUT `/api/accounts/me/learning-preferences` sau khi nhận token. Login có thể gửi `returnTo` là đích ký hiệu hợp lệ; chưa chọn cấp độ luôn về SELECT_LEVEL, đã chọn mặc định TODAY. Email/password sai trả 401 INVALID_CREDENTIALS; email trùng khi đăng ký trả 409.

## Thông tin user trong JWT

Payload minh họa (không chứa mật khẩu hoặc password hash):

```json
{
  "iss": "be-learning-english",
  "aud": "be-learning-english-api",
  "sub": "11111111-1111-4111-8111-111111111111",
  "email": "mai@example.com",
  "roles": ["LEARNER"],
  "iat": 1894023000,
  "exp": 1896615000,
  "jti": "22222222-2222-4222-8222-222222222222"
}
```

`sub` là UUID tài khoản, `iat`/`exp` là Unix timestamp giây UTC, `jti` phân biệt mỗi token. Email/roles là snapshot lúc cấp; cấp độ và hồ sơ mới nhất lấy qua GET `/api/accounts/me`. Không đưa thông tin chat Telegram, đáp án hoặc dữ liệu riêng khác vào JWT. Token vẫn cần được giữ kín vì người giữ token có thể gọi API.

## Khóa ký JWT cho server

`JWT_SECRET` bắt buộc là Base64 của ít nhất 32 byte ngẫu nhiên. Thiếu, sai Base64 hoặc quá ngắn khiến app không khởi động. Không có khóa mặc định trong production; fixture `application-test.yml` chỉ thuộc test artifact.

Tạo cho phiên local bằng PowerShell (không in khóa ra màn hình):

```powershell
$jwtKeyBytes = New-Object byte[] 32
$jwtRng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$jwtRng.GetBytes($jwtKeyBytes)
$jwtRng.Dispose()
$env:JWT_SECRET = [Convert]::ToBase64String($jwtKeyBytes)
```

Giữ khóa trong secret manager hoặc file env có quyền đọc giới hạn; khi mở terminal mới cần nạp lại cùng khóa để giữ hiệu lực token. Thay khóa sẽ vô hiệu hóa mọi JWT đã cấp. Linux có thể tạo bằng `openssl rand -base64 32`, lưu trực tiếp vào file env riêng thay vì ghi khóa vào source. Không commit khóa hoặc dùng khóa test cho môi trường thật.

JWT tuân theo profile cố định của ứng dụng: HS256, issuer/audience cố định, roles là `["LEARNER"]` hoặc `["ADMIN","LEARNER"]` và đúng các claim trên; server không chấp nhận `alg=none`, thuật toán khác hoặc key do client chỉ định. Quyền mỗi request được lấy lại từ `account_role` trong DB, còn roles trong JWT là snapshot lúc cấp. Tài khoản public chỉ có LEARNER. Xem [tạo admin và API quản trị](ADMIN-AUTHORING.md). Tham chiếu: [RFC 7519](https://www.rfc-editor.org/rfc/rfc7519), [RFC 8725](https://www.rfc-editor.org/rfc/rfc8725).

## Gọi API tiếp theo

Ví dụ header:

```http
GET /api/accounts/me HTTP/1.1
Authorization: Bearer YOUR_ACCESS_TOKEN
```

PUT/POST/DELETE cũng dùng cùng header, không có bước lấy CSRF. Không gửi token trong query string, cookie hoặc URL. JWT có ba phần header.payload.signature. Payload đọc được bằng Base64URL, không được mã hóa; client có thể đọc thông tin user để hiển thị nhưng không tự sửa và không dùng thao tác decode thay cho xác minh chữ ký. Server chỉ cấp quyền sau khi kiểm tra chữ ký, issuer/audience, hạn dùng và trạng thái thu hồi trong DB.

Ví dụ PowerShell, không in token ra màn hình:

```powershell
$loginEmail = Read-Host 'Email'
$loginSecret = Read-Host 'Mật khẩu' -AsSecureString
$loginPassword = [System.Net.NetworkCredential]::new('', $loginSecret).Password
$loginBody = @{email=$loginEmail; password=$loginPassword} | ConvertTo-Json
$auth = Invoke-RestMethod -Method Post -Uri 'http://127.0.0.1:8080/api/auth/login' -ContentType 'application/json' -Body $loginBody
$apiHeaders = @{Authorization=('Bearer ' + $auth.accessToken)}
Invoke-RestMethod -Uri 'http://127.0.0.1:8080/api/accounts/me' -Headers $apiHeaders
```

Frontend giữ token trong bộ nhớ khi có thể và chỉ gửi tới API đáng tin cậy qua HTTPS ở môi trường thật. Không đưa token vào log, analytics, source hoặc trang tài liệu công khai. Việc đổi auth không tự mở CORS; frontend khác origin vẫn dùng proxy/chính sách được cấu hình có chủ đích.

## Hết hạn và logout

- Mặc định token sống 30 ngày (2.592.000 giây). Server cấu hình `ACCESS_TOKEN_TTL`/`app.auth.access-token-ttl`, từ 1 giây đến 30 ngày; cấu hình áp dụng cho token cấp mới. Nếu môi trường đang đặt `ACCESS_TOKEN_TTL` ngắn hơn, đổi thành `30d` rồi khởi động lại backend. Token đã cấp giữ hạn cũ; đăng nhập lại để nhận token 30 ngày.
- Thiếu/sai/hết hạn/đã thu hồi trả 401 AUTHENTICATION_REQUIRED và `WWW-Authenticate: Bearer`. Client xóa token và yêu cầu đăng nhập lại; không gọi refresh API.
- POST `/api/auth/logout` kèm token hiện tại trả 204 và thu hồi token đó ngay. Token của lần đăng nhập khác vẫn còn hiệu lực. Xóa token ở client sau logout.
- Token được lưu dạng SHA-256 hash trong DB, cùng account/expiry/revoked; raw token chỉ trả khi cấp. Token còn hạn tồn tại qua restart server nếu giữ nguyên JWT_SECRET; cookie đăng nhập cũ không còn xác thực được.
- `/api/auth/csrf` chỉ giữ tương thích route cũ, đã deprecated; trả `not-required`, không cấp access token hay session. Client mới bỏ qua.

## Swagger và webhook Telegram

Mở Swagger UI của backend local → gọi register/login → copy **chỉ chuỗi accessToken** → **Authorize → bearerAuth** → dán token → Authorize. Swagger tự thêm `Bearer`; không dán thêm tiền tố lần nữa. Các API mới nhận token này. [Swagger hợp nhất](swagger.json) mô tả mục đích, điều kiện, trình tự và lỗi của từng endpoint.

Trang [index.html](index.html) vẫn là chế độ tra cứu, không cần nhập token. Webhook `/api/telegram/webhook` tiếp tục xác thực bằng `X-Telegram-Bot-Api-Secret-Token` của server, không dùng access token người học. Các route Telegram settings/link/schedule/history dùng Bearer như API riêng tư khác.

JWT thay thế định dạng opaque trước đây; các token opaque cũ cần đăng nhập lại. Không thêm migration sau V8. Nâng cấp backend cần áp dụng V8 tạo bảng `account_access_token`. Client cũ dùng session/CSRF cần chuyển sang cơ chế mới và đăng nhập lại; không chạy migration production trong quá trình phát triển. [Source](../src/main/java/com/learningenglish/account/security/AccessTokenService.java), [security chain](../src/main/java/com/learningenglish/account/security/SecurityConfiguration.java).
