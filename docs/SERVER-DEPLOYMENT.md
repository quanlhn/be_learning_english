# Deploy backend lên server và dùng Cloudflare

Auth cập nhật 27/11/2026: [access token](AUTHENTICATION.md), không dùng session cookie/CSRF, chưa có refresh token.

Cập nhật 27/11/2026. Mô hình hướng dẫn: **một server Ubuntu chạy JAR + PostgreSQL**, Cloudflare Tunnel cung cấp đường HTTPS đến server, Cloudflare Pages có thể host giao diện tài liệu API riêng. Các lệnh dưới đây là thao tác bạn chạy trên server của mình.

## Cloudflare Free dùng được phần nào

| Thành phần | Vai trò và chi phí cần phân biệt |
|---|---|
| Cloudflare Pages | Host HTML/JS/JSON tĩnh của tài liệu Swagger trên `pages.dev`, có gói Free với giới hạn công bố; không chạy JAR/PostgreSQL |
| Quick Tunnel | Tạo URL HTTPS tạm thời đến ứng dụng trên máy của bạn, không cần tài khoản/domain; dùng demo, phụ thuộc máy và tiến trình đang chạy |
| Named Cloudflare Tunnel | Kết nối đến server đang có, gắn hostname thuộc domain trên Cloudflare; server/domain vẫn do bạn cung cấp |
| Cloudflare Containers | Nơi có thể chạy container, nhưng hiện yêu cầu Workers Paid, không có quota compute ở Free trong bảng giá |

Để thử nghiệm không thuê VPS, dùng máy cá nhân + PostgreSQL local + Quick Tunnel. Máy cần bật và không sleep khi có người dùng hoặc lịch Telegram. Để có hostname ổn định, dùng server/VM/máy luôn bật và named tunnel; domain có thể có phí nếu bạn chưa sở hữu. Không coi đây là một gói JVM + PostgreSQL managed miễn phí của Cloudflare. [Quick Tunnels](https://developers.cloudflare.com/tunnel/get-started/quick-tunnels/), [điều kiện named tunnel](https://developers.cloudflare.com/tunnel/get-started/), [Pages Free limits](https://developers.cloudflare.com/pages/platform/limits/), [Containers pricing](https://developers.cloudflare.com/containers/platform/pricing/).

## Demo HTTPS bằng máy local

1. Chạy thành công các bước trong [LOCAL-DEVELOPMENT](LOCAL-DEVELOPMENT.md), kiểm tra health trên `127.0.0.1:8080`.
2. Cài `cloudflared` theo [hướng dẫn tải chính thức](https://developers.cloudflare.com/cloudflare-one/networks/connectors/cloudflare-tunnel/downloads/), đúng hệ điều hành/CPU. Sau khi cài mở terminal mới và kiểm tra:

```text
cloudflared --version
cloudflared tunnel --url http://127.0.0.1:8080
```

3. Giữ cả terminal Java và cloudflared. Mở URL `https://<random>.trycloudflare.com/actuator/health` được in ra. URL này công khai; chỉ dùng dữ liệu/tài khoản demo.
4. Dừng tunnel hoặc máy sleep thì URL ngừng hoạt động. Khởi động tunnel mới có hostname mới; Telegram cần đăng ký lại webhook nếu dùng URL cũ.

Đây là chuyển tiếp đến máy local, ứng dụng không được upload/chạy trong Cloudflare. Không dùng URL ngẫu nhiên làm địa chỉ production lâu dài. Với profile `local`, Swagger runtime có thể đọc ở URL tunnel nhưng `servers` do project sinh vẫn trỏ `127.0.0.1:8080`; không dùng Try it out từ hostname tunnel để gọi sang localhost. Dùng Swagger local cùng origin hoặc client trỏ đúng URL public. [Giới hạn Quick Tunnel](https://developers.cloudflare.com/tunnel/get-started/quick-tunnels/).

## 1. Chuẩn bị server Ubuntu

Ví dụ dùng Ubuntu 24.04, có SSH và quyền sudo. Server cần internet outbound để lấy packages, kết nối Cloudflare và Telegram nếu bật bot. Hướng dẫn giữ port ứng dụng/database ở loopback, không cần mở 8080/5432 cho Internet.

```bash
sudo apt-get update
sudo apt-get install -y openjdk-17-jre-headless postgresql postgresql-client curl ca-certificates
java -version
sudo systemctl enable --now postgresql
sudo -u postgres psql
```

Trong psql tạo DB mới, bỏ qua các câu tạo nếu đã có:

```sql
CREATE ROLE learning_english LOGIN;
\password learning_english
CREATE DATABASE learning_english OWNER learning_english;
\q
```

Ứng dụng dùng role riêng này. Không trỏ vào DB cũ/production khác để thử migration. Với database managed bên ngoài, dùng URL/TLS/CA theo nhà cung cấp; chỉnh `DB_*` bên dưới và bỏ phụ thuộc PostgreSQL local khỏi unit file.

Tạo user chạy app và thư mục lưu release. Nếu user đã tồn tại thì bỏ qua lệnh useradd:

```bash
sudo useradd --system --user-group --home-dir /opt/learning-english --shell /usr/sbin/nologin learningenglish
sudo install -d -o root -g root -m 0755 /opt/learning-english/releases/20261127-1
sudo install -d -o root -g learningenglish -m 0750 /etc/learning-english
```

## 2. Build JAR chuẩn và chuyển lên server

Build trên máy phát triển hoặc CI bằng JDK 17, tại root repository:

```powershell
.\mvnw.cmd clean verify
scp target/be-learning-english-0.0.1-SNAPSHOT.jar deploy@SERVER_IP:~/learning-english-app.jar
```

Thay `deploy@SERVER_IP` bằng SSH user/host của bạn. Build chuẩn **không** có `-Preference`; `clean` loại class/resource mẫu còn lại từ lần build trước. Không cần Maven hoặc source code trên server để chạy JAR.

Trên server, lần deploy đầu:

```bash
sudo install -o root -g root -m 0644 "$HOME/learning-english-app.jar" /opt/learning-english/releases/20261127-1/app.jar
sudo ln -s /opt/learning-english/releases/20261127-1 /opt/learning-english/current
```

`current` là symlink đến release đang chạy. Tên thư mục release là ví dụ; tạo tên mới mỗi lần nâng cấp để giữ bản cũ cho rollback tương thích.

## 3. Cấu hình server

Tạo file env riêng, không đưa vào repository:

```bash
sudo touch /etc/learning-english/app.env
sudo chmod 0600 /etc/learning-english/app.env
sudoedit /etc/learning-english/app.env
```

Nội dung mẫu, thay mật khẩu placeholder bằng mật khẩu bạn vừa đặt:

```ini
SPRING_PROFILES_ACTIVE=prod
SERVER_ADDRESS=127.0.0.1
SERVER_PORT=8080
SERVER_FORWARD_HEADERS_STRATEGY=framework
DB_URL=jdbc:postgresql://127.0.0.1:5432/learning_english
DB_USERNAME=learning_english
DB_PASSWORD="REPLACE_WITH_YOUR_DATABASE_PASSWORD"
JWT_SECRET="REPLACE_WITH_BASE64_OF_32_RANDOM_BYTES"
TELEGRAM_ENABLED=false
```

Thay JWT_SECRET bằng khóa tạo riêng (`openssl rand -base64 32`) và giữ ổn định qua deploy/restart; xem [hướng dẫn khóa JWT](AUTHENTICATION.md#khóa-ký-jwt-cho-server). Không dùng placeholder hoặc khóa test.

Đây là cú pháp `EnvironmentFile` của systemd: không có từ khóa `export` và không viết `DB_PASSWORD=$SOME_VARIABLE` để mong shell nội suy. `sudoedit` giúp tránh đưa mật khẩu vào command history. Profile prod tắt Swagger/OpenAPI; Bearer token phải truyền qua HTTPS ở môi trường thật. Bản giao diện tài liệu độc lập được trình bày trong [SWAGGER-UI](SWAGGER-UI.md).

`SERVER_FORWARD_HEADERS_STRATEGY=framework` giúp Spring hiểu HTTPS/host được reverse proxy chuyển tiếp; origin chỉ bind loopback và connector chạy cùng máy. Nếu đổi topology, cần xác định proxy đáng tin cậy trước khi tin các forwarded headers. [Spring Boot 3.5 reverse proxy](https://docs.spring.io/spring-boot/3.5/how-to/webserver.html#howto.webserver.use-behind-a-proxy-server).

## 4. Chạy JAR bằng systemd

Tạo `/etc/systemd/system/learning-english.service` bằng `sudoedit`:

```ini
[Unit]
Description=Learning English Spring Boot
Wants=network-online.target
After=network-online.target postgresql.service

[Service]
Type=simple
User=learningenglish
Group=learningenglish
WorkingDirectory=/opt/learning-english/current
EnvironmentFile=/etc/learning-english/app.env
ExecStart=/usr/bin/java -Xms128m -Xmx512m -jar /opt/learning-english/current/app.jar
Restart=on-failure
RestartSec=5
TimeoutStopSec=60
SuccessExitStatus=143
NoNewPrivileges=true
PrivateTmp=true
ProtectSystem=strict
ProtectHome=true
UMask=0027

[Install]
WantedBy=multi-user.target
```

`-Xmx512m` là heap mẫu, không phải tổng RAM tiến trình hay số đo tải. Điều chỉnh theo RAM và giám sát thực tế, chừa tài nguyên cho PostgreSQL/OS.

```bash
sudo systemctl daemon-reload
sudo systemctl enable --now learning-english
sudo systemctl status learning-english --no-pager
sudo journalctl -u learning-english -n 100 --no-pager
curl --fail --silent --show-error http://127.0.0.1:8080/actuator/health
```

Lần start này Flyway sẽ tạo/cập nhật schema trước khi Hibernate validate. Nếu fail, đọc log và kiểm tra DB/config/migration, không mở tunnel để che lỗi. Health mong đợi `{"status":"UP"}`. Không seed SQL demo lên production.

## 5. Tạo named Cloudflare Tunnel và hostname

Bạn cần tài khoản Cloudflare, domain đang trên Cloudflare và `cloudflared` trên server. Theo tài liệu hiện tại: Dashboard → **Networking → Tunnels → Create Tunnel**; đặt tên như `learning-english`, chọn OS/CPU. [Hướng dẫn chính thức](https://developers.cloudflare.com/tunnel/get-started/).

Cài connector từ repository chính thức trên Ubuntu:

```bash
sudo install -d -m 0755 /usr/share/keyrings
curl -fsSL https://pkg.cloudflare.com/cloudflare-main.gpg | sudo tee /usr/share/keyrings/cloudflare-main.gpg >/dev/null
echo 'deb [signed-by=/usr/share/keyrings/cloudflare-main.gpg] https://pkg.cloudflare.com/cloudflared any main' | sudo tee /etc/apt/sources.list.d/cloudflared.list
sudo apt-get update
sudo apt-get install -y cloudflared
command -v cloudflared
cloudflared --version
```

Nếu OS/package khác, dùng [Cloudflare packages](https://pkg.cloudflare.com/index.html). Unit dưới đây dùng `/usr/bin/cloudflared`; thay bằng kết quả `command -v` nếu khác. Dùng bản hỗ trợ `--token-file` (2025.4.0 trở lên).

Lấy **tunnel token** từ Dashboard, chỉ lưu token vào file riêng; không dán vào README, service command hoặc command history. Token này khác API token Cloudflare và khác Telegram webhook secret. Tạo user nếu chưa có:

```bash
sudo useradd --system --user-group --no-create-home --shell /usr/sbin/nologin cloudflared
sudo install -d -o root -g cloudflared -m 0750 /etc/cloudflared
sudo touch /etc/cloudflared/tunnel-token
sudo chown root:cloudflared /etc/cloudflared/tunnel-token
sudo chmod 0640 /etc/cloudflared/tunnel-token
sudoedit /etc/cloudflared/tunnel-token
```

File chứa đúng token, không thêm `TUNNEL_TOKEN=` hay dấu nháy. Nếu Dashboard đã cài một service cloudflared cho tunnel này, dùng service đó với token-file thay vì chạy hai connector/service không chủ đích.

Tạo `/etc/systemd/system/learning-english-tunnel.service`:

```ini
[Unit]
Description=Learning English Cloudflare Tunnel
Wants=network-online.target
After=network-online.target learning-english.service

[Service]
Type=simple
User=cloudflared
Group=cloudflared
ExecStart=/usr/bin/cloudflared tunnel --no-autoupdate run --token-file /etc/cloudflared/tunnel-token
Restart=on-failure
RestartSec=5
NoNewPrivileges=true
PrivateTmp=true

[Install]
WantedBy=multi-user.target
```

```bash
sudo systemctl daemon-reload
sudo systemctl enable --now learning-english-tunnel
sudo systemctl status learning-english-tunnel --no-pager
sudo journalctl -u learning-english-tunnel -n 50 --no-pager
```

Trong tunnel, thêm **published application route/public hostname**:

```text
Hostname: api.example.com
Service type: HTTP
Service URL: 127.0.0.1:8080
```

Thay `api.example.com` bằng hostname thuộc domain của bạn. Không bật tùy chọn tắt verify TLS vì origin này dùng HTTP loopback, không có certificate tự ký cần bỏ qua. Connector cần outbound đến Cloudflare; xem yêu cầu mạng ở tài liệu nhà cung cấp nếu firewall đang chặn. [Token-file](https://developers.cloudflare.com/cloudflare-one/networks/connectors/cloudflare-tunnel/configure-tunnels/run-parameters/#token-file).

Từ máy khác:

```bash
curl --fail --silent --show-error https://api.example.com/actuator/health
```

Sau đó thử đăng ký/đăng nhập và một API riêng bằng client có Bearer token. Gửi Bearer token qua HTTPS khi gọi public API; không dựa vào cookie đăng nhập. Với cấu hình hiện có, `/swagger-ui/index.html` và `/v3/api-docs` của prod không hoạt động.

## 6. Access token, cache, frontend và Telegram

- Chạy một instance JAR theo hướng dẫn này. Token lưu trong DB và vẫn dùng được sau restart nếu còn hạn/chưa thu hồi và JWT_SECRET không đổi. Không scale nhiều replica hoặc dùng máy hay sleep nếu chưa thiết kế điều phối scheduler/dữ liệu phù hợp.
- Nếu đặt rule cache tùy chỉnh trên Cloudflare, bypass `/api/*` và `/actuator/*`. Không cache dữ liệu theo người dùng/Authorization.
- Frontend Angular sau này nên gọi `/api` qua cùng origin bằng proxy. Pages docs riêng không biến thành frontend có quyền truy cập API; không mở CORS tùy ý chỉ để Swagger từ domain khác gọi được.
- Muốn bật Telegram, thêm các biến server theo [TELEGRAM-SETUP](TELEGRAM-SETUP.md), restart service, đăng ký webhook tới `https://api.example.com/api/telegram/webhook` với cùng secret. Các lệnh quản trị Telegram có thể chạy từ máy quản trị chứa token, không cần cài PowerShell trên Ubuntu server.
- Telegram không hoàn thành được Cloudflare Access login/CAPTCHA. Riêng đường webhook cần nhận được POST kèm secret, không có challenge đăng nhập tương tác phía trước; bảo vệ vẫn do webhook secret của backend. Không bỏ bảo vệ trên toàn bộ API.
- Cron/worker chạy trong JVM. Tắt JVM thì không có lượt gửi/hoàn tất trận tự động; khi chạy lại, lịch Telegram bỏ qua dồn các slot cũ theo thiết kế.

## 7. Nâng cấp và rollback

Trước mỗi nâng cấp: đọc migration mới, chạy tests bằng PostgreSQL test riêng, sao lưu DB. Ví dụ tạo custom-format backup trên server local:

```bash
sudo -u postgres pg_dump --format=custom --file=/var/lib/postgresql/learning_english-before-upgrade.dump learning_english
sudo chmod 0600 /var/lib/postgresql/learning_english-before-upgrade.dump
```

Chọn tên backup mới theo lần triển khai thay vì ghi đè bản cần giữ. Chuyển backup ra nơi lưu trữ phù hợp của bạn; thử restore vào DB test riêng để xác nhận sử dụng được. Không tự restore đè production theo hướng dẫn này.

Build/transfer JAR mới như bước 2, tạo thư mục release mới, ví dụ `20261201-1`. Sau khi chuẩn bị:

```bash
sudo install -d -o root -g root -m 0755 /opt/learning-english/releases/20261201-1
sudo install -o root -g root -m 0644 "$HOME/learning-english-app.jar" /opt/learning-english/releases/20261201-1/app.jar
sudo systemctl stop learning-english
readlink -f /opt/learning-english/current
sudo ln -sfn /opt/learning-english/releases/20261201-1 /opt/learning-english/current
sudo systemctl start learning-english
sudo journalctl -u learning-english -n 100 --no-pager
curl --fail --silent --show-error http://127.0.0.1:8080/actuator/health
```

Thư mục release mới phải có `app.jar` đã copy **trước** khi đổi symlink. Dừng service ngắn hạn trong quá trình nâng cấp; token còn hạn/chưa thu hồi vẫn sử dụng được sau start.

Chỉ trỏ symlink về JAR cũ khi schema hiện tại tương thích với JAR đó. Flyway không tự rollback migration; không xóa bảng, sửa file migration đã chạy hoặc đổi checksum để ép JAR cũ start. Khôi phục DB là kế hoạch riêng cần kiểm tra dữ liệu và thời điểm backup.

## 8. Chẩn đoán nhanh

| Hiện tượng | Kiểm tra |
|---|---|
| Service restart liên tục | journalctl; Java 17; env file; DB; quyền đọc JAR; Flyway/Hibernate |
| Local health không lên | Chưa phải lỗi Cloudflare; sửa ứng dụng/DB/port trước |
| Public 502 | Tunnel service có khỏe không, origin URL/port đúng không, local health có lên không |
| Tunnel không Healthy | Token-file/quyền đọc token, phiên bản cloudflared, outbound firewall |
| Public 401 | Private API cần Bearer token; truy cập `/` không phải màn hình web |
| Login rồi vẫn 401/403 | HTTPS, Authorization Bearer đúng token còn hạn; quyền thao tác |
| Swagger 404 ở prod | Đây là cấu hình hiện có; dùng trang tài liệu tĩnh hoặc Swagger local cho phát triển |
| Bot không gửi | Telegram enabled/secret, lịch bật, máy không sleep, có nội dung đúng area/level, provider có lỗi không |

Source đối chiếu: [prod config](../src/main/resources/application-prod.yml), [base config](../src/main/resources/application.yml), [token/security](../src/main/java/com/learningenglish/account/security/SecurityConfiguration.java), [migration](../src/main/resources/db/migration), [Telegram worker](../src/main/java/com/learningenglish/telegram/TelegramWorker.java).
