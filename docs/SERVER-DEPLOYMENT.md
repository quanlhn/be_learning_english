# Deploy backend với Cloudflare và domain mua tại Spaceship

Cập nhật: **28/11/2026**. Hướng dẫn dùng domain bạn đã mua tại **spaceship.com**, Cloudflare quản lý DNS/HTTPS và **Cloudflare Tunnel** chuyển request về máy chạy Spring Boot + PostgreSQL.

Domain của bạn là **`quanlhn.com`**, API dự kiến **`https://api.quanlhn.com`**. Các ví dụ Ubuntu bên dưới vẫn dùng `example.com`; thay bằng domain thật khi thực hiện.

**Nếu dùng máy Windows hiện tại:** làm bước 1–2 để kích hoạt domain, sau đó chuyển sang [chạy server trên Windows](WINDOWS-SERVER.md). Hướng dẫn đó thay cho bước Ubuntu 3–9, dùng PowerShell và hostname thật `api.quanlhn.com`; không cần cài Ubuntu, WSL hoặc Docker. Các phần cache, Telegram và nguyên tắc sao lưu bên dưới vẫn áp dụng.

## Mô hình triển khai và những thứ cần có

```mermaid
flowchart LR
    Client[Trình duyệt / API client / Telegram] -->|HTTPS: api.example.com| CF[Cloudflare]
    CF <-->|Tunnel mã hóa do connector mở outbound| Connector[cloudflared trên Ubuntu]
    Connector -->|HTTP: 127.0.0.1:8080| App[Spring Boot JAR]
    App -->|127.0.0.1:5432| DB[(PostgreSQL)]
    Spaceship[Spaceship: đăng ký và gia hạn domain] -.->|Ủy quyền nameserver| DNS[Cloudflare DNS]
```

| Thành phần | Bạn dùng để làm gì |
|---|---|
| Spaceship | Giữ quyền sở hữu, gia hạn domain và đặt nameserver do Cloudflare cấp; domain vẫn nằm trong tài khoản Spaceship |
| Cloudflare DNS | Quản lý các bản ghi DNS sau khi đổi nameserver; có thể chọn gói Free khi thêm domain |
| Cloudflare Tunnel | Gắn hostname cố định vào backend, không cần public IP cố định hoặc mở port inbound cho API |
| Server Ubuntu 24.04 | Chạy Java 17, PostgreSQL và cloudflared; có SSH, sudo và Internet outbound |
| Máy phát triển Windows | Có source backend, JDK 17, Maven Wrapper và `scp` để build/chuyển JAR |

Bạn chỉ cần đổi nameserver để dùng Cloudflare, không cần chuyển nhà đăng ký (transfer) hay mua lại domain. Cloudflare Tunnel vẫn cần máy chạy ứng dụng; máy đó phải luôn bật. [Thêm domain có sẵn vào Cloudflare](https://developers.cloudflare.com/fundamentals/manage-domains/add-site/), [Cloudflare Tunnel](https://developers.cloudflare.com/tunnel/).

Các bước 1–2 thực hiện trên dashboard; bước 3–8 ghi rõ lệnh chạy ở máy phát triển hay server. Đây là tài liệu thao tác, không tự thay đổi DNS hoặc triển khai lên tài khoản của bạn.

## 1. Thêm domain vào Cloudflare

1. Đăng nhập [Cloudflare Dashboard](https://dash.cloudflare.com/), vào **Domains → Onboard a domain**. Một số giao diện hiển thị **Add a domain/Add a site**.
2. Nhập domain gốc, ví dụ `example.com`, không nhập `https://`, `/api` hoặc `api.example.com`.
3. Chọn gói **Free**, rồi rà soát các bản ghi được quét tự động.
4. Nếu domain đang có website/email, đối chiếu với DNS hiện tại và bổ sung bản ghi thiếu trước khi đổi nameserver: A/AAAA/CNAME, MX, TXT SPF/DKIM/DMARC, bản ghi xác minh và các bản ghi dịch vụ khác. Host mail phải để **DNS only**.
5. Ghi lại **đúng hai nameserver được cấp riêng cho domain này**. Không dùng nameserver từ ví dụ hoặc từ một domain khác.

Chưa cần tạo bản ghi `api`; route Tunnel ở bước 8 sẽ tạo bản ghi đó. Domain mới chưa có dịch vụ thì không cần giữ các bản ghi parking để chạy API. Nguồn: [onboard và rà soát DNS](https://developers.cloudflare.com/fundamentals/manage-domains/add-site/).

## 2. Đổi nameserver tại Spaceship

### 2.1. Kiểm tra DNSSEC trước khi đổi

Nếu domain hiện có DNSSEC, tắt DNSSEC/xóa **DS cũ tại nhà đăng ký** trước khi đổi nameserver. Chờ TTL của DS cũ hết; kiểm tra bằng `dig DS example.com` trên máy có `dig`. DS còn cache có thể làm DNS trả `SERVFAIL` sau khi chuyển. Nếu chưa bật DNSSEC/không có DS thì bỏ qua phần này. Xem [quy trình DNSSEC khi chuyển DNS](https://developers.cloudflare.com/dns/dnssec/).

### 2.2. Đặt nameserver Cloudflare

Trên tài khoản Spaceship:

1. Mở **Advanced DNS**, chọn domain đã mua.
2. Tại **Nameservers**, bấm **Change → Custom nameservers**.
3. Điền hai nameserver Cloudflare đã cấp ở bước 1, thay cho nameserver cũ.
4. Bấm **Save nameserver settings** và xác nhận chuyển sang Custom DNS nếu được hỏi.

Spaceship có thể báo các kết nối hosting/email hiện tại bị ngắt; hãy hoàn tất việc sao chép DNS trước khi xác nhận. Sau chuyển đổi, chỉnh bản ghi tại **Cloudflare**, vì bản ghi ở Spaceship trở thành **Inactive records**. Quá trình cập nhật có thể mất tới **48 giờ**. Nguồn: [đổi nameserver tại Spaceship](https://www.spaceship.com/knowledgebase/connect-domain-custom-nameservers/).

### 2.3. Xác nhận domain đã Active

Quay lại Cloudflare, yêu cầu kiểm tra nameserver nếu có nút tương ứng và chờ trạng thái **Active**. Trên máy Windows, thay domain rồi chạy:

```powershell
Resolve-DnsName -Name example.com -Type NS -Server 1.1.1.1
```

Kết quả phải khớp cặp nameserver Cloudflare đã cấp. Trạng thái **Pending nameserver update** nghĩa là việc chuyển DNS chưa hoàn tất; chưa dùng hostname public để kết luận backend lỗi.

Sau khi DNS ổn định, có thể bật lại DNSSEC tại **Cloudflare → DNS → Settings**, rồi đăng ký DS mới do Cloudflare cấp ở mục DNSSEC của Spaceship nếu TLD/giao diện hỗ trợ. Nếu không thấy chỗ nhập DS, liên hệ Spaceship để xác nhận hỗ trợ. Không tái sử dụng DS cũ. [Bật DNSSEC với nhà đăng ký bên ngoài](https://developers.cloudflare.com/dns/dnssec/).

## 3. Chuẩn bị server Ubuntu và PostgreSQL

SSH vào server bằng tài khoản có sudo. Các lệnh Bash từ phần này chạy trên **Ubuntu**, trừ khối PowerShell build ở bước 4. Giữ cổng `8080` và `5432` ở loopback; Tunnel không cần mở inbound `80/443`. Giữ quyền SSH của bạn khi cấu hình firewall. Connector cần outbound tới Cloudflare trên cổng `7844` (QUIC/UDP hoặc HTTP/2/TCP), cùng kết nối cần thiết cho DNS, tải package và Telegram nếu bật bot. [Yêu cầu kết nối Tunnel](https://developers.cloudflare.com/tunnel/get-started/).

```bash
sudo apt-get update
sudo apt-get install -y openjdk-17-jre-headless postgresql postgresql-client curl ca-certificates openssl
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

Kiểm tra bằng tài khoản ứng dụng; `psql` sẽ hỏi mật khẩu:

```bash
psql -h 127.0.0.1 -U learning_english -d learning_english -c "SELECT current_database(), current_user;"
```

Tạo user chạy app và thư mục lưu release. Nếu user đã tồn tại thì bỏ qua lệnh useradd:

```bash
sudo useradd --system --user-group --home-dir /opt/learning-english --shell /usr/sbin/nologin learningenglish
sudo install -d -o root -g root -m 0755 /opt/learning-english/releases/20261127-1
sudo install -d -o root -g learningenglish -m 0750 /etc/learning-english
```

## 4. Build JAR chuẩn và chuyển lên server

Trên **máy phát triển Windows**, mở PowerShell tại thư mục project cha `learning_english`, rồi vào backend chứa `pom.xml`:

```powershell
Set-Location .\be_learning_english
.\mvnw.cmd clean verify
scp target/be-learning-english-0.0.1-SNAPSHOT.jar deploy@SERVER_IP:~/learning-english-app.jar
```

Nếu terminal đã ở `be_learning_english`, bỏ lệnh `Set-Location`. Thay `deploy@SERVER_IP` bằng SSH user/host thực tế; `SERVER_IP` chỉ dùng cho SSH, không cần đưa vào DNS của API. Chỉ chuyển JAR sau khi `clean verify` báo **BUILD SUCCESS**. Linux/macOS dùng `sh mvnw clean verify` trong thư mục backend.

Build chuẩn **không** có `-Preference`; `clean` loại class/resource mẫu còn lại từ lần build trước. Không cần Maven hoặc source code trên server để chạy JAR.

Trên server, lần deploy đầu:

```bash
sudo install -o root -g root -m 0644 "$HOME/learning-english-app.jar" /opt/learning-english/releases/20261127-1/app.jar
sudo ln -s /opt/learning-english/releases/20261127-1 /opt/learning-english/current
```

`current` là symlink đến release đang chạy. Tên thư mục release là ví dụ; tạo tên mới mỗi lần nâng cấp để giữ bản cũ cho rollback tương thích.

## 5. Cấu hình môi trường production

Tạo file env riêng, không đưa vào repository:

```bash
sudo touch /etc/learning-english/app.env
sudo chmod 0600 /etc/learning-english/app.env
sudoedit /etc/learning-english/app.env
```

Nội dung mẫu, thay hai placeholder bí mật trước khi khởi động:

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

Tạo `JWT_SECRET` riêng bằng `openssl rand -base64 32`, dán kết quả vào file env và giữ ổn định qua deploy/restart. `DB_PASSWORD` là mật khẩu của role `learning_english` vừa tạo. Xem [hướng dẫn khóa JWT](AUTHENTICATION.md#khóa-ký-jwt-cho-server); không dùng placeholder hoặc khóa test.

Đây là cú pháp `EnvironmentFile` của systemd: không có từ khóa `export` và không viết `DB_PASSWORD=$SOME_VARIABLE` để mong shell nội suy. `sudoedit` giúp tránh đưa mật khẩu vào command history. Profile prod tắt Swagger/OpenAPI; Bearer token phải truyền qua HTTPS ở môi trường thật. Bản giao diện tài liệu độc lập được trình bày trong [SWAGGER-UI](SWAGGER-UI.md).

`SERVER_FORWARD_HEADERS_STRATEGY=framework` giúp Spring hiểu HTTPS/host được reverse proxy chuyển tiếp; origin chỉ bind loopback và connector chạy cùng máy. Nếu đổi topology, cần xác định proxy đáng tin cậy trước khi tin các forwarded headers. [Spring Boot 3.5 reverse proxy](https://docs.spring.io/spring-boot/3.5/how-to/webserver.html#howto.webserver.use-behind-a-proxy-server).

## 6. Chạy backend bằng systemd

Trên Ubuntu, chạy `sudoedit /etc/systemd/system/learning-english.service`, rồi dán:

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

## 7. Cài cloudflared và tạo Tunnel cố định

Chỉ tiếp tục khi health local trả `UP` và domain trên Cloudflare đã **Active**. Trong **Cloudflare Dashboard → Networking → Tunnels → Create Tunnel**, đặt tên `learning-english`, chọn OS Ubuntu/Linux và CPU của server. Nếu giao diện có lựa chọn connector, dùng **cloudflared**. Giữ màn hình cài đặt để lấy tunnel token. [Tạo Tunnel bằng dashboard](https://developers.cloudflare.com/tunnel/get-started/).

### 7.1. Cài connector trên Ubuntu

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

Nếu OS/package khác, dùng [Cloudflare packages](https://pkg.cloudflare.com/index.html). Unit dưới đây dùng `/usr/bin/cloudflared`; thay bằng kết quả `command -v` nếu khác. Dùng bản hỗ trợ [--token-file](https://developers.cloudflare.com/cloudflare-one/networks/connectors/cloudflare-tunnel/configure-tunnels/run-parameters/#token-file) (2025.4.0 trở lên).

### 7.2. Lưu tunnel token

Dashboard hiển thị lệnh cài service có tunnel token. Với cách tạo service riêng dưới đây, chỉ sao chép **giá trị token** vào file, không chạy thêm lệnh cài service chứa token. Token này khác API token Cloudflare, JWT_SECRET và Telegram webhook secret. Không dán token vào Git hoặc command history. Tạo user nếu chưa có:

```bash
sudo useradd --system --user-group --no-create-home --shell /usr/sbin/nologin cloudflared
sudo install -d -o root -g cloudflared -m 0750 /etc/cloudflared
sudo touch /etc/cloudflared/tunnel-token
sudo chown root:cloudflared /etc/cloudflared/tunnel-token
sudo chmod 0640 /etc/cloudflared/tunnel-token
sudoedit /etc/cloudflared/tunnel-token
```

File chứa đúng token, không thêm `TUNNEL_TOKEN=` hay dấu nháy. Nếu Dashboard đã cài một service cloudflared cho tunnel này, dùng service đó với token-file thay vì chạy hai connector/service không chủ đích.

### 7.3. Chạy connector bằng systemd

Chạy `sudoedit /etc/systemd/system/learning-english-tunnel.service`, rồi dán:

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

Quay lại dashboard, chờ connector **Healthy** rồi chọn **Continue** nếu được hỏi. `Healthy` chỉ xác nhận kết nối tới Cloudflare; cần bước 8–9 để kiểm tra API. [Ý nghĩa trạng thái Tunnel](https://developers.cloudflare.com/tunnel/troubleshooting/https-origins/).

## 8. Gắn `api.<domain>` vào Tunnel và kiểm tra HTTPS

### 8.1. Tạo route cho API

Trong **Networking → Tunnels → learning-english → Routes → Add route → Published application**, nhập:

```text
Subdomain: api
Domain: example.com (chọn domain thật trong danh sách)
Path: để trống
Service URL: http://127.0.0.1:8080
```

Nếu giao diện tách Type và URL, chọn **HTTP**, nhập **127.0.0.1:8080**. Lưu bằng **Add route/Save**. Để Path trống để chuyển cả `/api/...` và `/actuator/health` về backend. Service URL là địa chỉ nội bộ, không điền `https://api.example.com`. [Tạo published application](https://developers.cloudflare.com/cloudflare-one/networks/connectors/cloudflare-tunnel/get-started/create-remote-tunnel/).

Dashboard tự tạo DNS trỏ hostname tới Tunnel. Vào **Cloudflare → domain → DNS → Records** kiểm tra:

| Type | Name | Target | Proxy status |
|---|---|---|---|
| CNAME | `api` | `<TUNNEL_UUID>.cfargotunnel.com` | **Proxied** (đám mây cam) |

Nếu báo hostname đã tồn tại, kiểm tra A/AAAA/CNAME cũ của **riêng `api`**; chỉ thay bản ghi đó khi xác nhận không còn dịch vụ cần giữ. Không tạo thêm A record `api → SERVER_IP`, không xóa bản ghi mail hoặc domain gốc. Sau khi đổi nameserver, không tạo bản ghi API trong Spaceship. Nguồn: [DNS của Tunnel](https://developers.cloudflare.com/tunnel/concepts/routing/).

### 8.2. HTTPS và chứng chỉ

Vào **SSL/TLS → Edge Certificates** kiểm tra **Universal SSL** đã Active. Cloudflare cấp chứng chỉ cho domain gốc và subdomain cấp một như `api.example.com`; việc cấp có thể mất 15 phút đến 24 giờ sau khi kích hoạt domain. Hướng dẫn dùng `api.example.com` để nằm trong phạm vi đó. [Universal SSL](https://developers.cloudflare.com/ssl/edge-certificates/universal-ssl/enable-universal-ssl/).

Đường từ client tới Cloudflare dùng HTTPS; Tunnel tới connector được mã hóa; connector tới Spring Boot cùng máy dùng HTTP loopback. Không cần mua chứng chỉ tại Spaceship hoặc cài Nginx/Certbot cho mô hình này. Giữ **Automatic SSL/TLS** hoặc **Full (strict)** nếu đang chọn thủ công; giao thức local do **Service URL** quyết định. Không bật **No TLS Verify** để sửa lỗi origin HTTP. [Giao thức origin và mã hóa Tunnel](https://developers.cloudflare.com/tunnel/troubleshooting/https-origins/).

Có thể bật **Always Use HTTPS** tại Edge Certificates để chuyển request HTTP sang HTTPS. Nếu domain đang có dịch vụ khác, kiểm tra tác động vì tùy chọn này áp dụng cho cả zone; API client và webhook vẫn phải cấu hình URL HTTPS ngay từ đầu. [Always Use HTTPS](https://developers.cloudflare.com/ssl/edge-certificates/additional-options/always-use-https/).

## 9. Kiểm tra từ ngoài server

Trên máy Windows khác server, dùng hostname thật:

```powershell
Resolve-DnsName -Name api.example.com -Type A -Server 1.1.1.1
Invoke-RestMethod -Uri https://api.example.com/actuator/health
```

Trên Linux/macOS có thể dùng:

```bash
curl --fail --silent --show-error https://api.example.com/actuator/health
```

Health mong đợi `{"status":"UP"}`. DNS trả IP của Cloudflare là bình thường khi Proxied; truy vấn CNAME public có thể không hiển thị target Tunnel nên kiểm tra target trong dashboard.

Sau đó thử POST `/api/auth/register` hoặc `/api/auth/login`, rồi GET `/api/accounts/me` kèm `Authorization: Bearer <accessToken>` bằng Postman/client theo [AUTHENTICATION](AUTHENTICATION.md). Backend dùng JWT access token, không dùng session cookie/CSRF và chưa có refresh token.

Đây là hostname backend: `/` có thể trả 401, không phải trang giao diện. Prod tắt `/swagger-ui/index.html` và `/v3/api-docs`; đọc tài liệu tĩnh theo [SWAGGER-UI](SWAGGER-UI.md). Khi `UP` chưa có dữ liệu bài học, không seed SQL demo lên production để xử lý.

## 10. Cache, frontend và Telegram

- Chạy một instance JAR theo hướng dẫn này. DB lưu hash, hạn dùng và trạng thái thu hồi token; token vẫn dùng được sau restart nếu còn hạn/chưa thu hồi và JWT_SECRET không đổi. Không scale nhiều replica hoặc dùng máy hay sleep nếu chưa thiết kế điều phối scheduler/dữ liệu phù hợp.
- Trong Cloudflare **Caching → Cache Rules**, đặt **Bypass cache** cho hostname API `api.example.com`, đặc biệt nếu đã có rule cache toàn bộ. Nếu chia sẻ hostname với nội dung tĩnh, bypass `/api/*` và `/actuator/*`. Không cache response theo người dùng/Authorization. [Cache Rules](https://developers.cloudflare.com/cache/how-to/cache-rules/).
- Nếu frontend ở `example.com` hoặc `app.example.com` và gọi `api.example.com`, đó là khác origin dù cùng domain gốc. Backend hiện chưa cấu hình CORS cho triển khai này. Cần triển khai proxy cùng origin để frontend gọi `/api`, hoặc cấu hình danh sách CORS được phép trong một thay đổi riêng trước khi chạy frontend thật; không bật wildcard tùy ý. Cloudflare Pages có thể host giao diện tài liệu tĩnh theo [SWAGGER-UI](SWAGGER-UI.md).
- Muốn bật Telegram, thêm các biến server theo [TELEGRAM-SETUP](TELEGRAM-SETUP.md), restart service, đăng ký webhook tới `https://api.example.com/api/telegram/webhook` với cùng secret. Các lệnh quản trị Telegram có thể chạy từ máy quản trị chứa token, không cần cài PowerShell trên Ubuntu server.
- Telegram không hoàn thành được Cloudflare Access login/CAPTCHA. Riêng đường webhook cần nhận được POST kèm secret, không có challenge đăng nhập tương tác phía trước; bảo vệ vẫn do webhook secret của backend. Không bỏ bảo vệ trên toàn bộ API.
- Cron/worker chạy trong JVM. Tắt JVM thì không có lượt gửi/hoàn tất trận tự động; khi chạy lại, lịch Telegram bỏ qua dồn các slot cũ theo thiết kế.

## 11. Nâng cấp, sao lưu và rollback

Trước mỗi nâng cấp: đọc migration mới, chạy `clean verify`, kiểm tra migration trên PostgreSQL test riêng và sao lưu DB. Bộ test mặc định dùng H2, không thay cho bước kiểm tra PostgreSQL. Ví dụ tạo custom-format backup trên server local:

```bash
sudo -u postgres pg_dump --format=custom --file=/var/lib/postgresql/learning_english-before-upgrade.dump learning_english
sudo chmod 0600 /var/lib/postgresql/learning_english-before-upgrade.dump
```

Chọn tên backup mới theo lần triển khai thay vì ghi đè bản cần giữ. Chuyển backup ra nơi lưu trữ phù hợp của bạn; thử restore vào DB test riêng để xác nhận sử dụng được. Không tự restore đè production theo hướng dẫn này.

Build/transfer JAR mới như bước 4, tạo thư mục release mới, ví dụ `20261201-1`. Sau khi chuẩn bị:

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

Nếu chỉ thay file env, chạy `sudo systemctl restart learning-english`; nếu sửa unit file, chạy thêm `sudo systemctl daemon-reload` trước khi restart. Nâng cấp JAR không yêu cầu đổi nameserver, tạo lại Tunnel hoặc sinh lại JWT_SECRET. Kiểm tra cả health local và public sau mỗi nâng cấp.

## 12. Chẩn đoán nhanh

| Hiện tượng | Kiểm tra |
|---|---|
| Cloudflare vẫn Pending | Hai nameserver tại Spaceship có khớp cặp được Cloudflare cấp không; chờ cập nhật DNS |
| DNS trả SERVFAIL sau đổi NS | DS/DNSSEC cũ tại nhà đăng ký hoặc cache chưa hết TTL |
| Sửa DNS trên Spaceship không có tác dụng | Khi dùng Custom nameservers Cloudflare, quản lý bản ghi tại Cloudflare; Spaceship giữ Inactive records |
| Không chọn được domain trong route | Domain đã thêm và Active trong đúng tài khoản Cloudflare chưa |
| NXDOMAIN ở `api.<domain>` | Đã tạo published application route và có bản ghi `api` trong Cloudflare DNS chưa |
| Service restart liên tục | journalctl; Java 17; env file; DB; quyền đọc JAR; Flyway/Hibernate |
| Local health không lên | Chưa phải lỗi Cloudflare; sửa ứng dụng/DB/port trước |
| Public 502 | Tunnel service có khỏe không, origin URL/port đúng không, local health có lên không |
| Tunnel không Healthy | Token-file/quyền đọc token, phiên bản cloudflared, outbound firewall |
| Lỗi Cloudflare 1033 | Tunnel không có connector hoạt động; kiểm tra service và outbound 7844 |
| HTTPS lỗi chứng chỉ | Universal SSL Active chưa; hostname có nằm trong chứng chỉ không; không dùng curl -k để coi là thành công |
| Public 401 | Private API cần Bearer token; truy cập `/` không phải màn hình web |
| Login rồi vẫn 401/403 | HTTPS, Authorization Bearer đúng token còn hạn; quyền thao tác |
| Swagger 404 ở prod | Đây là cấu hình hiện có; dùng trang tài liệu tĩnh hoặc Swagger local cho phát triển |
| Client nhận HTML challenge thay JSON | Kiểm tra Cloudflare Access/WAF/Bot rule; webhook không thực hiện được login/CAPTCHA |
| Frontend lỗi CORS dù health chạy | Frontend và API khác origin; cần proxy cùng origin hoặc thay đổi CORS đã được kiểm soát |
| Bot không gửi | Telegram enabled/secret, lịch bật, máy không sleep, có nội dung đúng area/level, provider có lỗi không |

Đọc thêm [chẩn đoán Tunnel](https://developers.cloudflare.com/tunnel/troubleshooting/). Kiểm tra theo thứ tự: **DNS → connector → health local → HTTPS public → Bearer token/webhook**, tránh đổi nhiều lớp cấu hình cùng lúc.

## Thử tạm bằng máy cá nhân

Nếu chưa có server luôn bật, chạy theo [LOCAL-DEVELOPMENT](LOCAL-DEVELOPMENT.md), cài [cloudflared](https://developers.cloudflare.com/cloudflare-one/networks/connectors/cloudflare-tunnel/downloads/) đúng hệ điều hành rồi mở terminal khác:

```text
cloudflared tunnel --url http://127.0.0.1:8080
```

Lệnh Quick Tunnel trả URL ngẫu nhiên `https://<random>.trycloudflare.com`; dùng cho demo, không thay cho bước gắn domain Spaceship. Máy sleep hoặc dừng Java/cloudflared thì API ngừng; chạy lại có thể đổi URL và phải cập nhật Telegram webhook. Chỉ dùng tài khoản/dữ liệu thử nghiệm. [Quick Tunnels](https://developers.cloudflare.com/tunnel/get-started/quick-tunnels/).

Với profile local, Swagger sinh URL server `127.0.0.1:8080`; dùng Swagger local cùng origin để Try it out, hoặc API client trỏ URL tunnel. Không lấy khả năng mở trang Swagger qua tunnel làm bằng chứng URL gọi API đã đúng.

Source project đối chiếu: [pom.xml](../pom.xml), [prod config](../src/main/resources/application-prod.yml), [base config](../src/main/resources/application.yml), [token/security](../src/main/java/com/learningenglish/account/security/SecurityConfiguration.java), [migration](../src/main/resources/db/migration), [Telegram worker](../src/main/java/com/learningenglish/telegram/TelegramWorker.java).
