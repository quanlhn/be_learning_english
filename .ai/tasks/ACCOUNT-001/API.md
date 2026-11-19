# API luồng 01 — tài khoản và chọn cấp độ

Ngày xác minh: 2026-11-19. Backend chạy cùng origin với Angular qua dev proxy/reverse proxy. Sử dụng cookie phiên `JSESSIONID`, không có JWT hoặc token trong localStorage. Với dev khác port, cấu hình Angular proxy `/api` đến backend; backend không mở CORS tùy ý.

## Endpoints

| Method | Path | Quyền / dữ liệu / kết quả |
|---|---|---|
| GET | `/api/auth/csrf` | Public; trả `{headerName, token}` và tạo session nếu cần |
| POST | `/api/auth/register` | Public + CSRF; `{email,password}` -> 201, Location `/api/accounts/me`, `{account,nextStep:"SELECT_LEVEL"}`; tự đăng nhập |
| POST | `/api/auth/login` | Public + CSRF; `{email,password,returnTo?}` -> 200 `{account,nextStep}` |
| POST | `/api/auth/logout` | CSRF; 204, hủy session và cookie; do Spring Security filter xử lý |
| GET | `/api/accounts/me` | Session LEARNER; trả hồ sơ của chính người gọi |
| GET | `/api/accounts/learning-options` | Session LEARNER; `{learningLevels:["B1","B2","C1","C2"],studyAreas:[...]}` |
| PUT | `/api/accounts/me/learning-preferences` | Session LEARNER + CSRF; thay toàn bộ default/override, trả hồ sơ đã lưu |

Đăng ký: email trim đầu/cuối, lowercase Locale.ROOT, tối đa 254 ký tự và đúng định dạng. Không loại dấu chấm, dấu cộng hoặc sửa theo nhà cung cấp email. Mật khẩu 8–128 ký tự, không trim; chỉ lưu PBKDF2 salted hash có version prefix. Giới hạn mật khẩu là mặc định triển khai vì SRS chưa quy định độ dài. Đăng nhập không tiết lộ email có tồn tại hay không.

`returnTo` chỉ nhận `SELECT_LEVEL`, `TODAY`, `LEARN`, `REVIEW`, `PLAY_WITH_FRIENDS`, `PROFILE`, `TELEGRAM_SETTINGS`. Đây là ký hiệu do Angular ánh xạ đến route; backend không redirect đến URL người dùng cung cấp. Nếu chưa có default level, luôn trả SELECT_LEVEL. Nếu đã thiết lập và không truyền returnTo, trả TODAY.

## Cấp độ

```json
{
  "defaultLevel": "B2",
  "areaLevels": {"READING": "C1"}
}
```

Cả `defaultLevel` và `areaLevels` đều bắt buộc. Các khu hợp lệ: `VOCABULARY`, `GRAMMAR`, `PRONUNCIATION`, `READING`, `LISTENING`; giá trị B1/B2/C1/C2. `areaLevels: {}` xóa các override. Đây là PUT thay toàn bộ, nên khi chỉ đổi default và muốn giữ override, client gửi lại map hiện tại.

Hồ sơ có `id` (UUID), `email`, `defaultLevel`, `areaLevels`, `effectiveLevels`, `levelConfigured`; không có password/hash. Với ví dụ trên, effectiveLevels.READING=C1, LISTENING=B2. Trước khi chọn cấp độ: defaultLevel=null, hai map rỗng, levelConfigured=false. Sau khi lưu, Angular hiển thị lựa chọn Cấu hình Telegram hoặc Để sau -> Hôm nay. Không cần gọi API Telegram/skip để hoàn tất luồng 01; liên kết/lịch bot sẽ được triển khai trong luồng 05. Từ Hồ sơ có thể điều hướng trở lại cấu hình Telegram.

## CSRF, cookie và frontend

1. Trước register/login, GET `/api/auth/csrf`; giữ cookie phiên và gửi token theo `headerName` trả về (mặc định `X-CSRF-TOKEN`) trên mọi POST/PUT/PATCH/DELETE.
2. Sau register/login thành công, GET csrf lại: session ID đổi và token cũ bị xóa. Sau logout cũng lấy token mới trước lần đăng nhập tiếp theo.
3. Khi đọc hồ sơ trả 401, client giữ đích hợp lệ, mở Đăng nhập rồi gửi returnTo. Không gửi URL tùy ý. Khi 403 `CSRF_INVALID`, lấy token mới; nếu session đã hết hạn, thao tác tiếp theo với token mới vẫn cần đăng nhập.
4. Cookie HttpOnly, SameSite=Lax, chỉ theo cookie (không URL rewriting), hết hạn sau 30 phút không hoạt động. `prod` bật Secure, cần HTTPS. Phiên nằm trong bộ nhớ server; restart yêu cầu đăng nhập lại.

Ví dụ fetch cùng origin (biến password lấy từ form, không ghi vào source/log):

```javascript
async function csrf() {
  return (await fetch('/api/auth/csrf', {credentials: 'same-origin'})).json();
}
const protection = await csrf();
const response = await fetch('/api/auth/register', {
  method: 'POST', credentials: 'same-origin',
  headers: {'Content-Type': 'application/json', [protection.headerName]: protection.token},
  body: JSON.stringify({email, password})
});
const result = await response.json();
// Kiểm tra response.ok trước khi dùng result; sau thành công lấy csrf() lại.
```

Angular cần interceptor fetch/giữ token từ endpoint và gắn header này; cơ chế cookie XSRF-TOKEN mặc định không áp dụng vì backend dùng CSRF trong session. Swagger local/dev hiển thị cookie scheme, logout và tham số header; gọi csrf rồi copy token khi thử request thay đổi dữ liệu.

## Lỗi

ProblemDetail, không có rejectedValue hoặc thông tin SQL:

| Status/code | Ý nghĩa |
|---|---|
| 400 + `errors[{field,message}]` | Email/password/default/map không hợp lệ; malformed JSON/enum dùng generic detail |
| 409 EMAIL_ALREADY_REGISTERED | Email chuẩn hóa đã có tài khoản; errors field=email |
| 401 INVALID_CREDENTIALS | Sai thông tin đăng nhập hoặc tài khoản không còn tồn tại |
| 401 AUTHENTICATION_REQUIRED | Chưa xác thực hoặc session không còn hợp lệ |
| 403 CSRF_INVALID | Thiếu/sai token CSRF |
| 403 ACCESS_DENIED | Không có role LEARNER |
| 409 CONCURRENT_UPDATE | Ghi đồng thời bị optimistic lock từ chối; tải lại hồ sơ và thử lại |

Migration: [V2](../../../src/main/resources/db/migration/V2__create_accounts_and_learning_preferences.sql). [Tests](../../../src/test/java/com/learningenglish/account/AccountFlowIT.java), [kết quả](RESULT.md). Chưa có môi trường PostgreSQL để xác minh trực tiếp; không chạy migration production từ task này.
