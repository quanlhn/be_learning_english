# Telegram trên Ubuntu VM qua Cloudflare Tunnel

Cập nhật **24/12/2026**, đối chiếu mã nguồn BE hiện tại. Áp dụng cho **systemd + Nginx + cloudflared**, theo [deploy Ubuntu VM](../../UBUNTU-VM-DEPLOYMENT.md) và [cập nhật BE/FE/DB](../../UPDATE-UBUNTU-VM.md). Các khối `bash` chạy trong phiên **SSH Ubuntu**, không chạy trong PowerShell. Từ Windows có thể SSH NAT bằng `ssh -p 2222 deploy@127.0.0.1`.

| Thành phần | Cấu hình theo dự án |
|---|---|
| BE systemd | `learning-english`, nghe `127.0.0.1:8080` |
| Env BE | `/etc/learning-english/app.env` qua `EnvironmentFile` |
| Tunnel systemd | `learning-english-tunnel` |
| Frontend | `https://learning.quanlhn.com` → Nginx `127.0.0.1:8090` |
| API | `https://api.quanlhn.com` → BE `http://127.0.0.1:8080` |
| Webhook đăng ký với Telegram | **`https://api.quanlhn.com/api/telegram/webhook`** |

Luồng nhận: Telegram → HTTPS Cloudflare → connector Ubuntu → BE → DB của VM. Luồng gửi: BE → `https://api.telegram.org`. Tunnel token, bot token và webhook secret là ba giá trị khác nhau. Module mặc định tắt; BE không tự gọi `setWebhook` khi startup/build/test. API web dùng [Bearer access token](AUTHENTICATION.md); webhook có header secret riêng.

> **Đang chạy bản cũ và vừa cập nhật BE lên bản có nút bấm?** Triển khai BE mới trước, rồi chép lại helper ở mục 3 và chạy `telegram_admin setWebhook`, `telegram_admin setMyCommands`. Telegram giữ `allowed_updates` cũ (`["message"]`) cho tới khi đăng ký lại; khi đó nút A/B/C/D vẫn hiện nhưng bấm không có tác dụng. Trả lời bằng chữ vẫn chạy. Không cần liên kết lại tài khoản, không cần đổi token/secret. Bản này có migration **V17**, tự chạy khi BE khởi động: sao lưu DB trước khi cập nhật.

## 1. Bot và cấu hình BE trên VM

Tạo bot bằng `/newbot` tại [@BotFather](https://t.me/BotFather); lấy token và username. Username cấu hình **không có `@`**. Nếu đã có bot, dùng lại thông tin hiện có. [BotFather chính thức](https://core.telegram.org/bots/features#botfather).

BE/DB phải hoạt động trước; bản hiện tại có schema tới V18, phần Telegram bắt đầu từ V7. Flyway của BE áp dụng migration còn thiếu; không nhập lại DB Windows hoặc reset schema chỉ để bật bot. Cần nội dung đúng level/kỹ năng đã duyệt **và xuất bản cho learner**. Bắt đầu thử với VOCABULARY hoặc GRAMMAR.

```bash
sudo systemctl status learning-english --no-pager
curl --fail --silent --show-error http://127.0.0.1:8080/actuator/health
sudoedit /etc/learning-english/app.env
```

Giữ cấu hình DB/JWT hiện có, thêm hoặc sửa đúng một dòng cho mỗi biến:

```ini
TELEGRAM_ENABLED=true
TELEGRAM_BOT_USERNAME=your_learning_bot
TELEGRAM_BOT_TOKEN="DAN_TOKEN_THAT_TU_BOTFATHER"
TELEGRAM_WEBHOOK_SECRET="DAN_SECRET_ON_DINH_CUA_BAN"
```

Thay các giá trị mẫu trước khi restart. Nếu chưa có secret, chạy `openssl rand -hex 32` trong terminal riêng tư, chép chuỗi vừa sinh vào `app.env`. Ứng dụng yêu cầu secret **32–256 ký tự** thuộc `A–Z`, `a–z`, `0–9`, `_`, `-`. Nếu đã cấu hình thì giữ nguyên secret; không sinh lại mỗi lần restart. Không đưa token/secret vào FE, Git, screenshot hoặc chat. `app.env` dùng `KEY=value`, không thêm `export`; không cần `source` file này.

```bash
sudo chown root:root /etc/learning-english/app.env
sudo chmod 0600 /etc/learning-english/app.env
sudo systemctl restart learning-english
sudo systemctl status learning-english --no-pager
sudo journalctl -u learning-english -n 60 --no-pager
curl --fail --silent --show-error http://127.0.0.1:8080/actuator/health
```

Health phải `UP`. Đổi env chỉ cần restart BE; chỉ `daemon-reload` khi sửa unit. Worker mặc định bật; không chạy BE production với cờ `--app.telegram.worker-enabled=false` dùng cho test/tool. Tắt Telegram ở BE Windows hoặc dừng BE Windows nếu cùng bot đã chuyển sang VM, để lịch từ DB khác không tiếp tục gửi.

## 2. Cloudflare Tunnel

Giữ Tunnel đã deploy. Trong dashboard Cloudflare, chọn Tunnel của VM và kiểm tra **Published application routes**:

| Hostname | Service URL | Path |
|---|---|---|
| `api.quanlhn.com` | `http://127.0.0.1:8080` | Để trống |
| `learning.quanlhn.com` | `http://127.0.0.1:8090` | Để trống |

BE và cloudflared cùng chạy trực tiếp trong Ubuntu nên các địa chỉ loopback là của VM. Giữ nguyên `/api/telegram/webhook`, không rewrite/bỏ `/api`. Không cần forward cổng 8080/8090/5432 ra Windows/router, không tạo lại DNS nếu hostname đã trỏ đúng Tunnel. [Published applications](https://developers.cloudflare.com/cloudflare-one/networks/connectors/cloudflare-tunnel/routing-to-tunnel/).

```bash
sudo systemctl status learning-english-tunnel --no-pager
sudo journalctl -u learning-english-tunnel -n 60 --no-pager
curl --fail --silent --show-error https://api.quanlhn.com/actuator/health
```

Nếu đặt tên service khác, dùng tên thực tế. Với dự án là `learning-english-tunnel`, không cài thêm service cloudflared thứ hai. Connector Windows cũ của cùng Tunnel cần dừng nếu nó trỏ backend/DB khác, tránh request đi luân phiên hai máy. Để khôi phục connector, xem bước 8–9 trong [hướng dẫn VM](../../UBUNTU-VM-DEPLOYMENT.md); file tunnel token khác `app.env` của BE.

Webhook phải nhận POST trực tiếp, không bị Cloudflare Access chuyển sang đăng nhập hoặc challenge trình duyệt. Nếu hostname có Access, cấu hình exception chỉ cho **`api.quanlhn.com/api/telegram/webhook`** (application path riêng, Bypass/Everyone), giữ bảo vệ các đường dẫn khác; BE vẫn kiểm tra secret. [Bypass một endpoint công khai](https://developers.cloudflare.com/cloudflare-one/access-controls/policies/common-policies/#bypass-a-public-endpoint). Nếu WAF/challenge chặn, kiểm tra sự kiện và điều chỉnh đúng endpoint, không tắt toàn bộ bảo vệ website.

Thử routing **không gửi secret**, lệnh này không tạo update hợp lệ trong DB:

```bash
curl --silent --show-error -i \
  -X POST https://api.quanlhn.com/api/telegram/webhook \
  -H 'Content-Type: application/json' \
  --data '{"update_id":0}'
```

Khi BE bật Telegram, mong đợi **403 JSON**, code `TELEGRAM_WEBHOOK_FORBIDDEN`: request đã tới BE nhưng thiếu secret. `503 TELEGRAM_UNAVAILABLE` nghĩa là integration chưa bật. HTML/redirect là proxy/Access; `502` kiểm tra BE; `1033` kiểm tra connector. Không dùng GET webhook để kiểm tra vì chỉ đúng **POST** có security chain riêng.

## 3. Đăng ký webhook từ Ubuntu

Cần `python3` (thư viện chuẩn), `curl`, `openssl` trên VM. Helper sau đọc cấu hình Telegram trong `app.env` bằng sudo, không truyền token vào command line/history và không in URL Bot API chứa token. **Chép nguyên khối vào tab SSH quản trị**, gọi các lệnh bên dưới trong cùng tab:

```bash
telegram_admin() {
  sudo python3 - "$@" <<'PY'
import json, pathlib, re, sys, urllib.error, urllib.request

method = sys.argv[1] if len(sys.argv) == 2 else ''
if method not in {'getMe', 'setWebhook', 'setMyCommands', 'getWebhookInfo', 'deleteWebhook'}:
    raise SystemExit('Use: telegram_admin getMe|setWebhook|setMyCommands|getWebhookInfo|deleteWebhook')
keys = {'TELEGRAM_BOT_TOKEN', 'TELEGRAM_BOT_USERNAME', 'TELEGRAM_WEBHOOK_SECRET'}
config = {}
for line in pathlib.Path('/etc/learning-english/app.env').read_text().splitlines():
    key, separator, value = line.partition('=')
    if separator and key.strip() in keys:
        key, value = key.strip(), value.strip()
        if key in config:
            raise SystemExit('Duplicate Telegram configuration key; fix app.env first.')
        if len(value) >= 2 and value[0] == value[-1] and value[0] in {'"', "'"}:
            value = value[1:-1]
        config[key] = value
token = config.get('TELEGRAM_BOT_TOKEN', '')
username = config.get('TELEGRAM_BOT_USERNAME', '')
secret = config.get('TELEGRAM_WEBHOOK_SECRET', '')
if not re.fullmatch(r'[0-9]+:[A-Za-z0-9_-]{20,}', token):
    raise SystemExit('Invalid/missing bot token in app.env.')
if not re.fullmatch(r'[A-Za-z0-9_]{5,32}', username):
    raise SystemExit('Invalid/missing bot username in app.env.')
if not re.fullmatch(r'[A-Za-z0-9_-]{32,256}', secret):
    raise SystemExit('Invalid/missing webhook secret in app.env.')
payload = {}
if method == 'setWebhook':
    payload = {'url': 'https://api.quanlhn.com/api/telegram/webhook',
               'secret_token': secret, 'allowed_updates': ['message', 'callback_query'],
               'max_connections': 10, 'drop_pending_updates': False}
elif method == 'setMyCommands':
    commands = [('hoc', 'Lấy đề mới ngay'), ('on', 'Ôn các mục đến hạn'), ('de', 'Gửi lại câu chưa trả lời'),
                ('dict', 'Tra từ, ví dụ: /dict bar'), ('thongke', 'Kết quả và chuỗi ngày học'), ('lich', 'Xem lịch gửi bài'), ('tamdung', 'Tạm dừng lịch'),
                ('tieptuc', 'Bật lại lịch'), ('help', 'Cách trả lời và danh sách lệnh')]
    payload = {'commands': [{'command': name, 'description': text} for name, text in commands],
               'scope': {'type': 'all_private_chats'}}
elif method == 'deleteWebhook':
    payload = {'drop_pending_updates': False}
class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None
request = urllib.request.Request('https://api.telegram.org/bot' + token + '/' + method,
    data=json.dumps(payload).encode(), headers={'Content-Type': 'application/json'}, method='POST')
try:
    with urllib.request.build_opener(NoRedirect()).open(request, timeout=20) as response:
        result = json.load(response)
except urllib.error.HTTPError as error:
    raise SystemExit('Telegram API HTTP ' + str(error.code) + '; inspect credentials/network privately.') from None
except (urllib.error.URLError, TimeoutError, ValueError):
    raise SystemExit('Telegram API failed; inspect VM DNS/outbound HTTPS. Credentials were not printed.') from None
if not result.get('ok'):
    raise SystemExit('Telegram API returned ok=false.')
if method == 'getMe':
    actual = result['result'].get('username', '')
    if actual.lower() != username.lower():
        raise SystemExit('Bot username differs from TELEGRAM_BOT_USERNAME; fix app.env and restart BE.')
    print(json.dumps({'ok': True, 'username': actual}))
elif method == 'getWebhookInfo':
    fields = ('url', 'pending_update_count', 'last_error_date', 'last_error_message', 'allowed_updates')
    print(json.dumps({key: result['result'].get(key) for key in fields}, ensure_ascii=False, indent=2))
else:
    print(json.dumps({'ok': True, 'result': result.get('result')}))
PY
}

telegram_admin getMe
```

Chỉ tiếp tục nếu username khớp. Nếu sửa `app.env`, restart BE trước để BE/helper dùng cùng secret. Helper hỗ trợ các giá trị đơn giản có/không dấu nháy như mẫu, không dùng `export`, inline comment hoặc escape trong ba giá trị này.

```bash
telegram_admin setWebhook
telegram_admin getWebhookInfo
telegram_admin setMyCommands
```

`setWebhook` cần trả `ok:true,result:true`; `getWebhookInfo.url` đúng bảng đầu và `allowed_updates` có đủ **`message` và `callback_query`**. `setMyCommands` chỉ để Telegram gợi ý lệnh khi gõ `/`; bỏ qua thì lệnh vẫn chạy. Chạy lại lệnh này khi danh sách lệnh đổi. [setMyCommands](https://core.telegram.org/bots/api#setmycommands). Telegram gửi secret qua `X-Telegram-Bot-Api-Secret-Token`; không dùng JWT hay bot token cho header này. Không dùng `getUpdates` khi webhook đang đăng ký. Helper giữ `drop_pending_updates:false` để không bỏ tin chờ. [setWebhook](https://core.telegram.org/bots/api#setwebhook), [getWebhookInfo](https://core.telegram.org/bots/api#getwebhookinfo).

Nếu dùng domain khác, thay URL trong helper và route tương ứng trước khi đăng ký. Giữ bot/webhook cho đúng môi trường, không đăng ký lại bot này từ Windows sang backend khác trong lúc VM đang phục vụ.

## 4. Liên kết tài khoản trên giao diện

1. Mở `https://learning.quanlhn.com`, đăng nhập và cấu hình cấp độ học.
2. Vào **`/profile/telegram`**, tạo liên kết, mở deep link và bấm **Start** trong chat riêng. Chỉ nhắn `/start` không có mã sẽ không liên kết được.
3. Trở lại web, kiểm tra `linked:true`. Mã dùng một lần, mặc định hạn 10 phút; xin mã mới sẽ thay mã cũ. Không chia sẻ deep link.
4. Một tài khoản Telegram chỉ gắn một tài khoản web. Đổi tài khoản thì ngắt liên kết ở tài khoản cũ trước. Bot không xử lý group hoặc tin từ bot khác.

API tương ứng (cùng origin FE qua Nginx, cần Bearer JWT của người đăng nhập): POST `/api/telegram/link-token`, GET `/api/telegram/settings`, DELETE `/api/telegram/link`. Xem [Swagger](swagger.json). Telegram username có thể rỗng; liên kết không yêu cầu người dùng phải đặt username.

Ngắt liên kết trả 204, tạm dừng lịch và hủy tin chưa claim; lịch sử đã chấm được giữ. [Telegram deep linking](https://core.telegram.org/bots/features#deep-linking).

## 5. Đặt lịch và thử nhận đề

Trên web chọn kỹ năng, cấp độ, ngày/giờ/múi giờ rồi bật lịch. Thử lần đầu bằng **VOCABULARY hoặc GRAMMAR, C1, 1 câu**, đặt giờ vài phút tiếp theo và mở chat bot. API PUT `/api/telegram/schedule` thay toàn bộ lịch:

```json
{
  "daysOfWeek": ["MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY"],
  "times": ["07:00", "20:30"],
  "timezone": "Asia/Ho_Chi_Minh",
  "area": "GRAMMAR",
  "level": "C1",
  "purpose": "NEW_LEARNING",
  "questionCount": 3,
  "enabled": true,
  "reminderMinutes": 120,
  "quietFrom": "22:00",
  "quietTo": "06:30"
}
```

- Mỗi tài khoản một lịch; phải liên kết Telegram và cấu hình cấp độ trước khi lưu. Ngày MONDAY…SUNDAY; giờ chỉ tính tới phút. Múi giờ IANA, ví dụ `Asia/Ho_Chi_Minh`, `Asia/Bangkok`.
- Level: B1/B2/C1/C2; kỹ năng: VOCABULARY/GRAMMAR/PRONUNCIATION/READING/LISTENING, tùy nội dung bot đủ điều kiện bên dưới.
- `questionCount` từ **1 đến 10**, mỗi câu là một tin nhắn. Bot chọn theo kỹ năng/level/kiến thức, không gửi nguyên lesson web.
- `times`: 1 đến 6 giờ mỗi ngày, áp dụng cho mọi ngày đã chọn. Client cũ chỉ gửi `time` vẫn chạy như lịch một giờ. Khi cập nhật, triển khai BE trước rồi tới FE: FE mới chạy với BE cũ thì chỉ giờ đầu tiên được lưu.
- `reminderMinutes` (30 đến 720, bỏ trống là tắt): đề theo lịch còn câu chưa trả lời thì bot nhắc **một lần**, tính từ lúc câu hỏi tới khung chat, kèm nút gửi lại câu hỏi. Đề tự lấy bằng `/hoc`, `/on` không nhắc. Tạm dừng lịch cũng dừng nhắc.
- `quietFrom`/`quietTo` (bỏ trống là tắt): giờ yên lặng theo múi giờ của lịch, có thể qua nửa đêm. Giờ gửi phải nằm ngoài khoảng này. Đề bị trễ và tin nhắc đợi tới `quietTo`; tin trả lời lệnh, nút và kết quả vẫn gửi ngay. Ngoại lệ: đề ôn cũ được lịch gửi lại đúng lúc mất mạng có thể tới trong giờ yên lặng khi có mạng lại.
- Không đủ số câu thì bot gửi số câu đang có. Không có câu nào thì lượt đó là SKIPPED, bot nhắn lý do **một lần** và chỉ nhắn lại khi lý do hoặc kỹ năng/cấp độ/loại bài của lịch thay đổi.
- `NEW_LEARNING`: kiến thức chưa trả lời trên web và chưa được gửi/giữ chỗ trong lượt Telegram khác. `REVIEW`: mục ôn đến hạn trong lịch ôn chung; mục không có câu gửi được qua bot bị bỏ qua, các mục khác vẫn gửi. Còn đề ôn chưa trả lời thì bot gửi lại các câu đó trước, rồi thêm một đề mới cho đủ số câu của lịch; không câu nào bị gửi hai bản.
- Hết kiến thức mới thì `NEW_LEARNING` tiếp tục bằng câu chưa làm của kiến thức đã gặp, kiến thức lâu chưa gửi nhất đi trước. Trả lời đúng một mục chưa đến hạn không dời lịch ôn của mục đó.
- Settings trả `schedule.nextRunAt` UTC. Kiểm tra đúng ngày và giờ tương lai theo timezone. Worker mặc định tick 1 giây; downtime không dồn gửi mọi slot đã bỏ lỡ. DST được xử lý trong bộ tính lịch.
- POST `/api/telegram/schedule/pause` tạm dừng; bật lại bằng PUT lịch đầy đủ hoặc `/tieptuc` trong bot. Đổi lịch hủy đề chưa claim theo cấu hình cũ, nhưng giữ đề người học tự lấy bằng `/hoc`, `/on` và đề đã gửi được ít nhất một câu. Tin đã claim/đang gửi có thể hoàn tất sau khi pause/unlink.

**Giới hạn audio hiện tại:** bot bỏ qua `SELF_RECORDING`/shadowing và câu có audio riêng `/api/learning/media/...`. Toàn bộ câu Nghe và Phát âm hiện có đều dùng audio riêng, nên hai kỹ năng này **chỉ học được trên web**; bot và form lịch đều báo điều đó. Cần nội dung bot phù hợp; `sendAudio` hiện chỉ dùng URL **HTTPS công khai MP3/M4A**. Không đổi URL bytea riêng thành public hoặc đặt JWT vào URL để ép truy cập. Với đợt C1 đã xuất bản, dùng Từ vựng/Ngữ pháp/Reading để thử trước. Câu mới chỉ duyệt, chưa nằm trong lesson đã publish cũng chưa được chọn cho learner/bot.

## 6. Trả lời và xem lịch sử

Mỗi câu là một tin riêng. Câu trắc nghiệm có nút **A/B/C/D**, bấm là xong. Các dạng khác thì nhắn chữ, **không cần Reply**:

| Dạng | Nhắn khi đề có một câu |
|---|---|
| Trắc nghiệm | bấm nút, hoặc `B` |
| Điền từ | `made` |
| Ghép chữ | cả từ, ví dụ `study` |
| Sắp xếp câu | `3 1 2` hoặc gõ cả câu |
| Sửa lỗi | `2 for` (số của phần sai, cách sửa) |
| Reading: đáp án + bằng chứng | `B 1` (chữ đáp án, số câu chứng minh) |

Đề nhiều câu: thêm số câu, ví dụ `2=made`, hoặc Reply đúng tin của câu đó thì không cần số. Trả lời từng câu hay gộp nhiều dòng đều được:

```text
1=B
2=made
3=C
```

- Lựa chọn trắc nghiệm được đánh dấu ngay trên nút, ví dụ `✓ B`. Dấu này chỉ để xem: nếu Telegram không nhận lệnh sửa nút thì đáp án vẫn đã được ghi.
- Bot nhớ từng đáp án và báo còn câu nào. Đổi đáp án được cho tới khi trả lời câu cuối; đủ câu bot chấm **một lần**. Bấm lại nút của đề đã chấm chỉ hiện điểm cũ.
- Tin không Reply được tính cho đề chưa xong bot gửi gần nhất, **trong 24 giờ**. Đề cũ hơn: bấm nút, Reply tin câu hỏi, hoặc gõ `/de` để nhận lại rồi trả lời.
- Khi không Reply, bot không chấm: lời chào, câu trò chuyện ngắn (`ok`, `sorry`, `skip`, `khong biet`, `bo qua`...), biểu tượng cảm xúc, tên lệnh thiếu dấu `/`. Ở câu điền từ còn thêm: tin có dấu tiếng Việt, có dấu hỏi, hoặc dài hơn 4 từ. Bot nhắc cách trả lời và không cho biết tin đó đúng hay sai. Nếu đó là đáp án thật thì Reply tin câu hỏi hoặc nhắn `1=đáp án`. `on`, `help`, `start` vẫn được chấm ở câu điền từ, vì đó là đáp án tiếng Anh hợp lý. Ở câu ghép chữ, tin dùng đúng các chữ đã cho luôn được chấm.
- Khi Reply một câu, cả tin là đáp án của câu đó; chỉ `2=...` mới chuyển sang câu 2. Ghi lại số của chính câu đó cũng được: Reply câu 2 với `2. made` hay `2 made` đều là `made`.
- Có câu không gửi được: các câu đã nhận vẫn làm được. Bấm **Gửi lại** (hoặc `/de`) để nhận câu thiếu, hoặc **Chấm câu đã làm**. Trả lời hết câu đã nhận thì bot chấm luôn và ghi rõ câu nào không tính.
- Mã cũ (`t1,t2,t3`, `e2|for`, `2|for`, `B|s1`) vẫn dùng được. Câu ghép chữ vẫn nhận số thứ tự các chữ.
- Sai cú pháp thì bot chỉ cách sửa và chưa chấm. Đáp án tiếng Anh lẫn dấu tiếng Việt bị hỏi lại, vì thường do quên tắt bộ gõ.
- Update trùng không tạo kết quả thứ hai. Bot trả điểm, đáp án, giải thích và giờ ôn lại theo múi giờ của lịch; kiến thức sai trên web/bot gộp vào mục ôn chung.

| Lệnh | Việc |
|---|---|
| `/hoc` | Lấy đề mới ngay, **cả khi lịch đang tạm dừng**. Chọn thêm: `/hoc ngữ pháp C1 3` (1–10 câu). Không ghi gì thì theo lịch; chưa có lịch thì Từ vựng, 3 câu, cấp độ trong hồ sơ |
| `/on` | Ôn mục đến hạn, mọi kỹ năng; lọc được như `/hoc`. Mục đến hạn đang nằm trong đề ôn chưa trả lời thì gửi lại câu đó |
| `/de` | Gửi lại câu chưa trả lời của đề gần nhất |
| `/thongke` | Số đề, tỉ lệ đúng, chuỗi ngày, 7 ngày gần nhất, mục đến hạn |
| `/lich`, `/tamdung`, `/tieptuc` | Xem, tạm dừng, bật lại lịch |
| `/dict bar` | Tra từ, thành ngữ, kết hợp từ: tối đa 20 nút, từ khớp nhất ở trên; bấm một nút để xem giải nghĩa |
| `/help` | Cách trả lời và danh sách lệnh |

Giới hạn: hai lần lấy đề cách nhau 10 giây; tối đa 100 câu tự lấy mỗi ngày (theo múi giờ của lịch); `/de` dừng khi đã có 20 tin trong một phút. Đề theo lịch không tính vào các giới hạn này.

Chuỗi ngày đếm các ngày có ít nhất một đề được chấm trên Telegram, theo múi giờ của lịch (chưa có lịch thì `Asia/Ho_Chi_Minh`). Web xem cùng số liệu ở trang Telegram; GET `/api/telegram/statistics`.

Lịch sử ở trang Telegram trên web; GET `/api/telegram/deliveries`, `/api/telegram/deliveries/{id}`. Mục ôn ở `/api/review/items`, `/api/review/summary`.

## 7. Chẩn đoán nhanh

```bash
sudo journalctl -u learning-english -n 100 --no-pager
sudo journalctl -u learning-english-tunnel -n 60 --no-pager
telegram_admin getWebhookInfo
```

Không gửi env, token, deep link hoặc dữ liệu chat riêng khi chia sẻ kết quả. Không bật log HTTP body/URL Bot API. `last_error_date` có thể là lỗi cũ; sau khi sửa, thử deep link mới/Start rồi đối chiếu thời điểm lỗi và số update chờ.

| Hiện tượng | Kiểm tra / xử lý |
|---|---|
| Health local lỗi | BE, DB_URL của VM, JAR/migration, log systemd; xử lý trước Tunnel |
| Public 502 / Cloudflare 1033 | `learning-english-tunnel`, connector Healthy, route API 8080, connector Windows cũ |
| Webhook trả HTML/302/challenge | Access/WAF chặn; exception đúng POST webhook, giữ route khác |
| Webhook 503 `TELEGRAM_UNAVAILABLE` | `TELEGRAM_ENABLED=true`, giá trị hợp lệ trong `app.env`, restart đúng service |
| Webhook 403 `TELEGRAM_WEBHOOK_FORBIDDEN` | Thử thiếu secret thì đúng kỳ vọng; nếu Telegram báo lỗi, đối chiếu secret BE/helper và proxy giữ header |
| getMe lỗi / username khác | Bot token/username đúng bot, outbound DNS/HTTPS của VM; không in token |
| Web API 401/403 | Đăng nhập bằng tài khoản DB VM và JWT; không dùng webhook secret |
| Không liên kết sau Start | Deep link còn hạn, chat riêng, webhook đúng, getWebhookInfo, ngắt tài khoản cũ |
| Liên kết được nhưng không nhận đề | Lịch enabled, ngày/giờ/timezone/nextRunAt, worker, nội dung phù hợp đã publish |
| Bấm nút không có phản hồi, nút xoay mãi | `getWebhookInfo.allowed_updates` thiếu `callback_query`: chép lại helper mục 3, chạy `setWebhook` |
| Bấm nút báo "Không tìm thấy đề" | Đề thuộc lần liên kết cũ; gõ `/hoc` lấy đề mới |
| SKIPPED | `INSUFFICIENT_NEW_CONTENT`, `NO_MATCHING_DUE_ITEMS`, `CONTENT_UNAVAILABLE`; xem level, knowledge đã học và giới hạn audio |
| FAILED | Telegram từ chối, có thể token sai/bot bị block; kiểm tra provider/chat rồi thử slot sau |
| 429 | Queue dùng retry_after, tối đa 5 lần; không tự chạy vòng lặp gửi dồn |
| UNCERTAIN | Có thể đã gửi nhưng mất ACK; bot không tự gửi lại để tránh trùng. Câu nào thấy trong chat vẫn trả lời được; thiếu câu thì gõ `/de` |
| Mất mạng tới api.telegram.org | Thử lại sau 1 phút, giãn dần tới 5 phút một lần, không giới hạn số lần. Có mạng lại thì gửi ngay. Các tin cũ giữ thứ tự với nhau, nhưng câu trả lời cho lệnh vừa gõ có thể tới trước chúng. Quá **12 giờ** thì bỏ (`PROVIDER_UNREACHABLE`) để không dồn vào đề hôm sau |
| SENT + PARTLY_SENT | Một số câu bị từ chối hoặc quá hạn; phần còn lại vẫn làm và chấm được |
| SENT + AUDIO_UNAVAILABLE | Đề văn bản đã gửi; kiểm tra audio HTTPS MP3/M4A công khai |

Database dedup update/chấm một lần; gửi tin không bảo đảm exactly-once khi mất ACK. Khi chuyển VM/backup dữ liệu có sẵn liên kết và lịch, đối chiếu đúng bot trước khi bật lại để lịch cũ không gửi nhầm môi trường.

### Quay lại BE cũ sau khi đã chạy V17

V17 được giữ nguyên, không cần khôi phục DB. JAR cũ không đọc được lịch nhiều giờ, hoặc lịch 2 và 6 đến 10 câu, nên dừng BE, sao lưu DB, rồi đưa các lịch đó về dạng cũ trước khi chạy JAR cũ:

```sql
UPDATE telegram_schedule SET local_time = split_part(local_time, ',', 1),
    question_count = CASE WHEN question_count = 2 THEN 3 WHEN question_count > 5 THEN 5 ELSE question_count END;
```

## 8. Tạm dừng hoặc gỡ webhook

Ngừng lịch một người bằng pause trên web. Dừng toàn tích hợp bằng `TELEGRAM_ENABLED=false` rồi restart `learning-english`. Nếu muốn Telegram ngừng gọi webhook, trước khi tắt BE dùng helper trong cùng tab SSH:

```bash
telegram_admin deleteWebhook
telegram_admin getWebhookInfo
```

Lệnh giữ update chờ, không xóa lịch sử/DB. Đăng ký lại bằng `setWebhook` khi sẵn sàng; giữ bot token/secret ổn định. [deleteWebhook](https://core.telegram.org/bots/api#deletewebhook).

Hướng dẫn đã đối chiếu source/tài liệu chính thức; chưa đăng ký/gửi bot thật trên VM trong lần cập nhật tài liệu này. Kiểm tra thực tế một vòng **liên kết → `/hoc` → bấm nút → trả lời chữ → `/thongke` → lịch sử** bằng tài khoản thử. [Kiểm thử BE](../.ai/TESTING.md).
