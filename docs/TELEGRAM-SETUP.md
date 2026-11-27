# Kết nối Telegram — luồng 05

Auth cập nhật 27/11/2026: [access token](AUTHENTICATION.md), không dùng session cookie/CSRF, chưa có refresh token.

Cập nhật 2026-11-20. Backend đã có liên kết, lịch gửi, chấm reply và lịch sử trên web. Bạn cần bot của mình, PostgreSQL local/test có nội dung đã duyệt và một URL HTTPS trỏ về ứng dụng. Module mặc định tắt, không tự đăng ký webhook hay gửi tin thật khi build/test. [Swagger đầy đủ](swagger.json), [API tài khoản](../.ai/tasks/ACCOUNT-001/API.md).

## 1. Tạo bot và cấu hình backend

Trong Telegram mở [@BotFather](https://t.me/BotFather), dùng `/newbot`, đặt tên/username theo hướng dẫn và nhận bot token. Giữ token ở phía server; không đưa vào Angular, Git, screenshot hoặc file Swagger. Tên cấu hình bên dưới là username **không có @**. [Tài liệu BotFather chính thức](https://core.telegram.org/bots/features#botfather).

Mở PowerShell tại repository, export cấu hình PostgreSQL theo [setup project](../README-CODEX-SETUP.md). Ví dụ cấu hình Telegram không chứa token thật:

```powershell
$env:TELEGRAM_ENABLED = 'true'
$env:TELEGRAM_BOT_USERNAME = 'your_learning_bot'
$telegramToken = Read-Host 'Bot token từ BotFather' -AsSecureString
$env:TELEGRAM_BOT_TOKEN = [System.Net.NetworkCredential]::new('', $telegramToken).Password
$telegramSecretBytes = New-Object byte[] 32
$telegramRandom = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$telegramRandom.GetBytes($telegramSecretBytes)
$telegramRandom.Dispose()
$env:TELEGRAM_WEBHOOK_SECRET = [Convert]::ToBase64String($telegramSecretBytes).TrimEnd('=').Replace('+','-').Replace('/','_')
$env:SPRING_PROFILES_ACTIVE = 'local'
.\mvnw.cmd spring-boot:run
```

Lưu webhook secret vào secret manager/env ổn định của môi trường chạy: restart phải dùng lại cùng secret đang đăng ký với Telegram. Secret phải có 32–256 ký tự A–Z/a–z/0–9/_/-. Ví dụ trên sinh secret mới; chỉ chạy lại khi chủ động đăng ký lại webhook. `.env.example` chỉ là mẫu, Spring không tự đọc `.env`. `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` phải trỏ DB local/test của bạn. Flyway hiện tới V8 (V7 Telegram, V8 access tokens); giữ các migration đã áp dụng nguyên vẹn.

Kiểm tra bot token bằng `getMe` từ terminal server (không log URI có token):

```powershell
$telegramApi = 'https://api.telegram.org/bot' + $env:TELEGRAM_BOT_TOKEN
$botInfo = Invoke-RestMethod -Method Post -Uri ($telegramApi + '/getMe')
$botInfo.result.username
```

Username phải trùng `TELEGRAM_BOT_USERNAME`. Không xuất `$telegramApi` hoặc `$env:TELEGRAM_BOT_TOKEN` ra log. Ứng dụng dùng HTTP client có timeout, không theo redirect và không ghi payload/token vào lỗi provider.

## 2. Đăng ký webhook HTTPS

Cho reverse proxy hoặc HTTPS tunnel bạn quản lý chuyển `https://your-domain.example/api/telegram/webhook` đến `http://127.0.0.1:8080/api/telegram/webhook`. Giữ nguyên header `X-Telegram-Bot-Api-Secret-Token`; không buộc cookie đăng nhập ở đường dẫn webhook. Các API web khác vẫn yêu cầu Bearer token như cũ. Bearer access token là JWT của account; không dùng JWT đó thay cho webhook secret. Chính sách CORS giữ nguyên.

Sau khi backend chạy, thực hiện **thủ công** với bot của bạn:

Các lệnh quản trị dưới đây cần terminal đã có cùng token/secret. Nếu backend đang chiếm terminal chạy Maven, mở terminal quản trị riêng và nạp lại **đúng các giá trị đã lưu** từ secret manager/env; không sinh secret mới trong terminal thứ hai. Đặt lại `$telegramApi` như bước 1 trong terminal đó.

```powershell
$telegramPublicBase = 'https://your-domain.example'
$telegramWebhookBody = @{
  url = $telegramPublicBase + '/api/telegram/webhook'
  secret_token = $env:TELEGRAM_WEBHOOK_SECRET
  allowed_updates = @('message')
  max_connections = 10
  drop_pending_updates = $false
} | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri ($telegramApi + '/setWebhook') `
  -ContentType 'application/json' -Body $telegramWebhookBody
Invoke-RestMethod -Method Post -Uri ($telegramApi + '/getWebhookInfo')
```

`setWebhook` thành công trả `ok:true,result:true`. `getWebhookInfo` cho biết URL, số update chờ và lỗi gửi gần nhất. Telegram gửi HTTPS POST, thử lại khi backend không trả 2xx và truyền secret qua header. Khi webhook đang hoạt động không dùng đồng thời `getUpdates`. [Bot API: setWebhook](https://core.telegram.org/bots/api#setwebhook), [getWebhookInfo](https://core.telegram.org/bots/api#getwebhookinfo).

Để gỡ webhook khi dừng thử nghiệm:

```powershell
Invoke-RestMethod -Method Post -Uri ($telegramApi + '/deleteWebhook') `
  -ContentType 'application/json' -Body '{"drop_pending_updates":false}'
```

Không tự bật integration trong production trước khi kiểm chứng DB/provider của môi trường đó. Không có lệnh đăng ký webhook chạy tự động trong source hoặc tests.

## 3. Liên kết tài khoản web

1. Đăng nhập web, chọn cấp độ. Lấy accessToken từ register/login và gửi Authorization: Bearer cho các API riêng tư, không cần CSRF.
2. POST `/api/telegram/link-token` (không cần body) trả 201, `deepLink` và `expiresAt`. Mã ngẫu nhiên dùng một lần, mặc định 10 phút, chỉ lưu hash trong DB. Mỗi lần xin mã mới sẽ vô hiệu mã cũ.
3. Mở `deepLink` bằng Telegram của chính bạn rồi bấm **Start** trong chat riêng. Bot nhận `/start <mã>`, liên kết và gửi xác nhận. Không chia sẻ deep link vì nó là bằng chứng liên kết.
4. GET `/api/telegram/settings` đến khi `linked:true`. `telegramUsername` có thể null nếu người dùng không có username. Bot không nhận câu trả lời trong group hoặc từ bot khác.
5. DELETE `/api/telegram/link` trả 204 để ngắt. Lịch được tạm dừng, mã cũ bị thu hồi, tin đề chưa được claim bị hủy; lịch sử đã chấm giữ nguyên. Một tài khoản Telegram chỉ gắn một tài khoản web; muốn đổi phải ngắt tài khoản cũ trước.

Khi mã hết hạn/đã dùng, quay lại web xin mã mới. Endpoint webhook xác thực bằng secret server, **không dùng** Bearer token của người học. [Telegram deep linking](https://core.telegram.org/bots/features#deep-linking).

## 4. Đặt lịch

PUT `/api/telegram/schedule` thay toàn bộ lịch của chính tài khoản (mỗi tài khoản một lịch):

```json
{
  "daysOfWeek": ["MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY"],
  "time": "20:30:00",
  "timezone": "Asia/Ho_Chi_Minh",
  "area": "GRAMMAR",
  "level": "B2",
  "purpose": "NEW_LEARNING",
  "questionCount": 1,
  "enabled": true
}
```

- `daysOfWeek`: ít nhất một ngày MONDAY…SUNDAY. `time` chỉ chính xác đến phút; seconds/nanoseconds phải bằng 0. `timezone` là IANA, ví dụ Asia/Ho_Chi_Minh, Asia/Bangkok, Europe/Paris.
- `level`: B1/B2/C1/C2. `area`: VOCABULARY/GRAMMAR/PRONUNCIATION/READING/LISTENING. Dạng SELF_RECORDING không có bộ chấm nên không gửi qua bot.
- `purpose`: NEW_LEARNING chọn kiến thức chưa trả trên web/chưa gửi hoặc dành cho một lượt Telegram đang chờ; REVIEW đọc lịch ôn chung mới nhất, lọc area/level và ưu tiên biến thể đã duyệt.
- `questionCount`: 1 hoặc 3/4/5. Nếu không đủ câu cho test, không gửi test thiếu; lưu SKIPPED + lý do. Nội dung production không tự seed; [nội dung mẫu local/test](../examples/README.md) là điểm bắt đầu để thử bằng DB scratch, không phải curriculum production.
- Response settings chứa `schedule.nextRunAt` UTC; giao diện có thể quy đổi về timezone. POST `/api/telegram/schedule/pause` để tạm dừng. Bật lại bằng PUT toàn bộ lịch với `enabled:true`. PUT thay cấu hình cũng hủy đề còn chờ chưa claim để không gửi cấu hình cũ.

Server lưu lần chạy tiếp theo, xử lý một slot hiện tại và chuyển tới giờ tương lai. Sau downtime không dồn gửi mọi slot đã bỏ lỡ. Với DST, giờ không tồn tại dịch tới giờ hợp lệ tiếp theo; giờ lặp dùng offset đầu, chỉ một lượt/ngày. Worker mặc định tick 1000ms, tối đa 50 lịch/lần và 50 tin/lần; cấu hình `app.telegram.tick-delay`, `app.telegram.worker-enabled`, `app.telegram.link-ttl` (mặc định 10m, tối đa 1h). Khi worker tắt, webhook vẫn nhận/lưu update nhưng không tự gửi queue.

## 5. Nhận đề và trả lời

Bot đánh số câu, hiển thị mã A/B/… cho lựa chọn, mã các mảnh/câu bằng chứng và cú pháp tương ứng. **Reply đúng tin đề**; có thể trả lời đề cũ sau khi bot đã gửi đề mới. Với đề dài chia nhiều tin, reply bất kỳ tin đề đã gửi của lượt đó sau khi đề gửi hoàn tất. Listening gửi thêm `sendAudio` khi có URL HTTPS công khai tới MP3/M4A; đường dẫn relative hoặc file khác hiện dưới dạng link trong đề. Chỉ dùng media do người biên soạn kiểm duyệt, server không tải media về.

| Dạng | Reply một câu |
|---|---|
| Trắc nghiệm | `B` |
| Điền từ | `made` |
| Ghép từ / sắp xếp câu | `t1,t2,t3` — dùng đủ mỗi mã một lần |
| Sửa lỗi | `segmentId|for` |
| Đáp án + bằng chứng Reading | `B|s1` |

Bài test 3–5 câu phải đủ mỗi số câu đúng một lần, mỗi đáp án một dòng:

```text
1=B
2=made
3=C
```

Thiếu câu, lặp số, sai mã hoặc cú pháp: bot báo phần cần sửa, chưa chấm và chưa cập nhật review; reply lại **toàn bộ** bài vào đề. Quy tắc hoa/thường/dấu câu theo bộ đáp án đã duyệt của từng phiên bản. Chỉ lần nộp hợp lệ đầu được chấm; webhook trùng không tạo kết quả thứ hai. Bài đã chấm nhận lại kết quả cũ nếu người dùng reply lần nữa.

Kết quả bot gồm điểm, đúng/sai từng câu, đáp án, giải thích và lịch ôn tiếp theo khi có. Xem GET `/api/telegram/deliveries` và `/api/telegram/deliveries/{id}` trên web; GET `/api/review/items` và `/summary` dùng cùng dữ liệu ôn. Lỗi cùng knowledgeKey trên web và Telegram gộp một mục, lịch sử giữ cả hai nguồn. Đúng khi ôn sẽ hẹn lại và mục không vào lượt ôn mới trước hạn; đề đã gửi vẫn chấm theo phiên bản đã giao.

## 6. Lỗi thường gặp và vận hành

| Hiện tượng | Cách kiểm tra |
|---|---|
| API trả 503 TELEGRAM_UNAVAILABLE | Bật env, cấu hình token/username/secret hợp lệ, restart backend |
| Web API 401/403 | Đăng nhập và gửi Bearer access token; webhook secret chỉ dùng cho webhook |
| Webhook 403 TELEGRAM_WEBHOOK_FORBIDDEN | `secret_token` lúc setWebhook phải trùng env; proxy giữ header; kiểm tra getWebhookInfo |
| Bot không liên kết | Mở deep link mới và Start trong chat riêng; mã có hạn và dùng một lần; Telegram đã gắn tài khoản khác thì phải ngắt trước |
| Không gửi bài | Xem enabled/nextRunAt, timezone và worker; kiểm tra nội dung approved đúng area/level; xem status/reason của delivery |
| SKIPPED | NO_MATCHING_DUE_ITEMS / INSUFFICIENT_NEW_CONTENT / CONTENT_UNAVAILABLE; không có tin đề hoặc điểm giả |
| FAILED | Telegram từ chối, ví dụ bot bị block/token không hợp lệ; sửa provider rồi chờ slot mới. Không lặp vô hạn tin lỗi |
| 429 | Queue lưu retry_after do Telegram trả, retry tối đa 5 lần; không ngủ giữ transaction |
| UNCERTAIN | Request có thể đã gửi nhưng mất ACK, hoặc process dừng khi đang gửi. Không tự gửi lại để tránh spam/trùng đề; xem log vận hành riêng và slot kế tiếp |
| SENT + AUDIO_UNAVAILABLE | Đề văn bản vẫn có thể trả lời; kiểm tra URL/định dạng audio công khai |

Không thể bảo đảm exactly-once gửi tin qua Bot API khi mất ACK vì provider không có khóa idempotency cho sendMessage. Database bảo đảm chấm một lần và webhook dedup. Khi pause/unlink, thao tác gửi **đã claim và đang chạy** có thể hoàn tất; queue chưa claim bị hủy. Token/secret và dữ liệu chat không xuất hiện trong DTO công khai/log ứng dụng. Không bật logging HTTP body/URI provider trong môi trường thật. [Bot API: retry_after](https://core.telegram.org/bots/api#responseparameters).

Chưa có live bot/token và PostgreSQL test trong workspace khi triển khai: tests dùng H2, provider giả và HTTP nội bộ. Trước khi dùng thật, chạy PostgreSQL gate trong [TESTING](../.ai/TESTING.md), liên kết một tài khoản test bằng các bước trên và kiểm tra một slot/sendAudio/reply thực. Không gửi credentials vào hội thoại.
