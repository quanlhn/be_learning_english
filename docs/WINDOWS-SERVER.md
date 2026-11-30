# Chạy server trên Windows với api.quanlhn.com

Cập nhật **28/11/2026**. Máy Windows hiện tại chạy cả PostgreSQL, backend Java và cloudflared. Domain `quanlhn.com` vẫn đăng ký tại Spaceship; Cloudflare chuyển HTTPS từ `api.quanlhn.com` về `http://127.0.0.1:8080` trên máy này.

Làm xong bước 1–2 của [SERVER-DEPLOYMENT](SERVER-DEPLOYMENT.md) và chờ domain **Active**, rồi dùng hướng dẫn này thay cho các bước Ubuntu. Không cần WSL, Docker, public IP cố định hoặc cấu hình port forwarding trên router. [Mô hình Tunnel](https://developers.cloudflare.com/tunnel/).

## 1. Kiểm tra công cụ

Mở PowerShell thường, vào thư mục backend:

```powershell
Set-Location 'C:\Users\Admin\Documents\Quan\projects\learning_english\be_learning_english'
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
java -version
mvn -version
psql --version
Get-Service -Name '*postgres*'
```

Các đường dẫn trên đã kiểm tra trên máy hiện tại: JDK 17 có ở vị trí này, `mvn` là Maven 3.9.16 và PostgreSQL 18 chạy dưới service `postgresql-x64-18`. Java mặc định ngoài terminal này đang là 25; thiết lập PATH ở trên giúp lệnh chạy JAR dùng Java 17 giống Maven. Các biến chỉ áp dụng cho terminal hiện tại.

Nếu dùng máy khác, thay đường dẫn JDK theo thực tế. Có thể dùng `mvnw.cmd` thay `mvn` khi wrapper hoạt động. Trên máy hiện tại, wrapper báo `Cannot index into a null array`; Maven cài sẵn chạy được nên hướng dẫn dùng `mvn`, không cần sửa wrapper để tiếp tục.

Nếu service PostgreSQL đang Stopped, mở PowerShell **Run as administrator** và chạy `Start-Service postgresql-x64-18`, sau đó quay lại terminal thường. Nếu `psql` không nằm trong PATH, thêm thư mục `bin` của PostgreSQL đã cài vào PATH hoặc mở SQL Shell từ Start menu. Máy chưa cài có thể dùng [Windows installer chính thức](https://www.postgresql.org/download/windows/).

## 2. Tạo database riêng cho server

Dùng database riêng để không đưa dữ liệu đang phát triển ra Internet. Mở `psql`:

```powershell
psql -h 127.0.0.1 -U postgres -d postgres
```

Nhập mật khẩu quản trị PostgreSQL đã đặt lúc cài. Trong psql:

```sql
CREATE ROLE learning_english_server LOGIN;
\password learning_english_server
CREATE DATABASE learning_english_server OWNER learning_english_server;
\q
```

`\password` yêu cầu nhập mật khẩu mới cho role ứng dụng. Nếu role/database đã tồn tại thì dùng lại và bỏ phần tạo, không xóa để chạy lại. Kiểm tra bằng mật khẩu của role mới:

```powershell
psql -h 127.0.0.1 -U learning_english_server -d learning_english_server -c "SELECT current_database(), current_user;"
```

## 3. Build JAR

Trong thư mục backend, với JDK 17 đã chọn ở bước 1:

```powershell
mvn clean verify
if ($LASTEXITCODE -ne 0) { throw 'Build failed; stop here.' }
Test-Path .\target\be-learning-english-0.0.1-SNAPSHOT.jar
```

Chỉ tiếp tục sau **BUILD SUCCESS** và `Test-Path` trả `True`. Không dùng profile `reference` cho server. Bộ test mặc định dùng H2; nếu đã tự đặt `TEST_DB_*` trong terminal thì cần kiểm tra chúng chỉ trỏ database test riêng theo [hướng dẫn kiểm thử](../.ai/TESTING.md).

## 4. Cấu hình và chạy backend — cửa sổ PowerShell A

Dùng **profile prod** khi đưa API ra Internet. Nhập mật khẩu DB qua hộp thoại; JWT key được tạo một lần và lưu ngoài repository bằng cơ chế bảo vệ của Windows:

```powershell
$ErrorActionPreference = 'Stop'
Set-Location 'C:\Users\Admin\Documents\Quan\projects\learning_english\be_learning_english'
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"

$env:SPRING_PROFILES_ACTIVE = 'prod'
$env:SERVER_ADDRESS = '127.0.0.1'
$env:SERVER_PORT = '8080'
$env:SERVER_FORWARD_HEADERS_STRATEGY = 'framework'
$env:DB_URL = 'jdbc:postgresql://127.0.0.1:5432/learning_english_server'
$env:DB_USERNAME = 'learning_english_server'
$dbCredential = Get-Credential -UserName $env:DB_USERNAME -Message 'Mat khau PostgreSQL cua role learning_english_server'
$env:DB_PASSWORD = $dbCredential.GetNetworkCredential().Password
$env:TELEGRAM_ENABLED = 'false'

$serverConfigDir = Join-Path $env:LOCALAPPDATA 'LearningEnglishServer'
New-Item -ItemType Directory -Path $serverConfigDir -Force | Out-Null
$jwtKeyPath = Join-Path $serverConfigDir 'jwt-key.xml'
if (-not (Test-Path -LiteralPath $jwtKeyPath)) {
    $jwtKeyBytes = New-Object byte[] 32
    $jwtRng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $jwtRng.GetBytes($jwtKeyBytes) } finally { $jwtRng.Dispose() }
    $jwtSecure = ConvertTo-SecureString -String ([Convert]::ToBase64String($jwtKeyBytes)) -AsPlainText -Force
    $jwtSecure | Export-Clixml -LiteralPath $jwtKeyPath -NoClobber
}
$jwtSecure = Import-Clixml -LiteralPath $jwtKeyPath
$env:JWT_SECRET = [System.Net.NetworkCredential]::new('', $jwtSecure).Password

java -Xms128m -Xmx512m -jar .\target\be-learning-english-0.0.1-SNAPSHOT.jar
```

Giữ cửa sổ A mở. Lần chạy đầu, Flyway áp dụng migration trên **database vừa chọn**; không dùng database production khác để thử. Không nhập SQL dữ liệu demo vào database public.

File `jwt-key.xml` giữ cùng khóa qua restart, không cần in/copy khóa ra màn hình. Trên Windows, SecureString xuất bằng Export-Clixml được bảo vệ bằng DPAPI, gắn với **cùng tài khoản Windows và cùng máy**. Không xóa file này khi nâng cấp; đổi máy/tài khoản cần kế hoạch chuyển khóa hoặc chấp nhận đăng nhập lại. Cách này không dùng nguyên trạng cho service chạy dưới SYSTEM. [Export-Clixml trên Windows](https://learn.microsoft.com/en-us/powershell/module/microsoft.powershell.utility/export-clixml?view=powershell-5.1).

Spring không tự đọc `.env`. `-Xmx512m` chỉ là mức heap mẫu; điều chỉnh nếu thiếu RAM. Prod tắt Swagger/OpenAPI, vì vậy dùng health/API client để kiểm tra.

## 5. Kiểm tra backend trước khi mở Tunnel

Mở **PowerShell B**, chạy:

```powershell
Invoke-RestMethod -Uri http://127.0.0.1:8080/actuator/health
```

Kết quả phải có `status: UP`. Nếu lỗi, đọc log cửa sổ A và sửa Java, DB, mật khẩu hoặc port trước. Không chạy thêm backend ở port 8080 nếu IDE đã chạy một instance khác. Profile prod không cung cấp giao diện ở `/`.

## 6. Cài và chạy Cloudflare Tunnel — cửa sổ PowerShell B

Máy hiện tại có `winget`; chạy lệnh cài sau và chấp nhận UAC nếu Windows yêu cầu:

```powershell
winget install --id Cloudflare.cloudflared --exact --source winget
```

Đóng/mở lại **cửa sổ B** sau khi cài để cập nhật PATH, giữ cửa sổ A chạy Java. Kiểm tra `cloudflared --version`. Nếu winget không cài được, dùng bản Windows từ [Cloudflare Downloads](https://developers.cloudflare.com/cloudflare-one/networks/connectors/cloudflare-tunnel/downloads/); nếu dùng executable trực tiếp, gọi bằng đường dẫn thật. [Package trên kho Microsoft](https://github.com/microsoft/winget-pkgs/tree/master/manifests/c/Cloudflare/cloudflared), [cú pháp winget install](https://learn.microsoft.com/en-us/windows/package-manager/winget/install).

Trong **Cloudflare Dashboard → Networking → Tunnels → Create Tunnel**:

1. Đặt tên `learning-english-windows`.
2. Chọn connector cloudflared nếu được hỏi, môi trường **Windows**, kiến trúc phù hợp máy.
3. Từ lệnh cài đặt được dashboard hiển thị, sao chép **riêng giá trị tunnel token**. Không chạy thêm lệnh `service install` vì hướng dẫn này chạy tương tác trước.

Trong cửa sổ B, nhập token bằng prompt để tránh ghi token vào lịch sử lệnh:

```powershell
$tunnelTokenSecure = Read-Host 'Tunnel token tu Cloudflare Dashboard' -AsSecureString
$env:TUNNEL_TOKEN = [System.Net.NetworkCredential]::new('', $tunnelTokenSecure).Password
try {
    cloudflared tunnel run
} finally {
    Remove-Item Env:TUNNEL_TOKEN -ErrorAction SilentlyContinue
}
```

cloudflared nhận token qua biến môi trường `TUNNEL_TOKEN`; đây là token của Tunnel, không phải JWT hoặc API token Cloudflare. Giữ cửa sổ B chạy và chờ dashboard báo **Healthy**. Nếu đã có Tunnel phục vụ hostname này, dùng lại Tunnel đó thay vì tạo route trùng. [Tạo Tunnel](https://developers.cloudflare.com/tunnel/get-started/), [tham số token](https://developers.cloudflare.com/cloudflare-one/networks/connectors/cloudflare-tunnel/configure-tunnels/run-parameters/#token).

## 7. Gắn hostname api.quanlhn.com

Trong Tunnel vừa tạo, mở **Routes → Add route → Published application**:

| Trường | Giá trị |
|---|---|
| Subdomain | `api` |
| Domain | `quanlhn.com` |
| Path | Để trống |
| Service URL | `http://127.0.0.1:8080` |

Nếu giao diện tách Type/URL, chọn **HTTP** và nhập **127.0.0.1:8080**. Lưu route; dashboard tạo bản ghi DNS cho hostname. Không nhập URL public vào Service URL, không cần A record trỏ IP mạng nhà. Nếu hostname đã có bản ghi, kiểm tra dịch vụ hiện tại trước khi thay riêng bản ghi `api`. [Cách định tuyến và tạo DNS](https://developers.cloudflare.com/tunnel/concepts/routing/).

Chờ chứng chỉ tại **SSL/TLS → Edge Certificates → Universal SSL** Active theo [hướng dẫn HTTPS](SERVER-DEPLOYMENT.md#82-https-và-chứng-chỉ). Kiểm tra từ trình duyệt hoặc cửa sổ PowerShell C:

```powershell
Invoke-RestMethod -Uri https://api.quanlhn.com/actuator/health
```

Thử thêm bằng điện thoại **tắt Wi-Fi, dùng 4G/5G** để xác nhận truy cập từ ngoài mạng nhà. Khi có `UP`, thử login và API riêng có Bearer token theo [AUTHENTICATION](AUTHENTICATION.md). Chỉ health `UP` chưa có nghĩa database đã có bài học.

## 8. Vận hành trên máy cá nhân

- Giữ PostgreSQL và **cả hai cửa sổ A/B** hoạt động. Tắt Java hoặc cloudflared, mất mạng, shutdown/sleep/hibernate thì API không truy cập được. Tắt màn hình riêng vẫn có thể để server chạy.
- Trong Windows Settings, tìm **Sleep** và chọn không tự sleep **khi cắm điện** nếu muốn máy phục vụ liên tục. Với laptop, kiểm tra cả hành vi đóng nắp. Hướng dẫn không tự đổi thiết lập nguồn của bạn.
- Dừng bằng Ctrl+C trong B rồi A; không cần dừng PostgreSQL nếu còn ứng dụng khác dùng. Sau reboot, kiểm tra PostgreSQL và chạy lại bước 4, 6; database, khóa JWT và hostname đã tạo được giữ lại.
- Đây là cách chạy thủ công, chưa tự khởi động sau reboot. Khi chuyển sang Task Scheduler/Windows Service, phải tự khởi động **cả Java và connector**, chọn tài khoản đọc được secret và Working directory đúng; cài service cho Tunnel riêng không tự bật backend.
- Không mở port 8080/5432 ra Internet. Backend bind loopback; PostgreSQL nên giới hạn kết nối local. Nếu PostgreSQL đang nghe mọi interface, kiểm tra listen_addresses/pg_hba.conf và Windows Firewall trước khi sử dụng, không cấp quyền firewall rộng cho Java/PostgreSQL.
- Cấu hình bypass cache cho API, frontend/CORS và Telegram theo [SERVER-DEPLOYMENT](SERVER-DEPLOYMENT.md#10-cache-frontend-và-telegram). Scheduler Telegram chỉ chạy khi JVM hoạt động.
- Nâng cấp: Ctrl+C dừng A, sao lưu DB bằng pgAdmin hoặc pg_dump, build JAR mới rồi chạy lại bước 4. Giữ nguyên khóa JWT, database và Tunnel. Khôi phục JAR cũ chỉ khi schema tương thích; không chạy lệnh Ubuntu/systemd trên Windows.

## Chẩn đoán

| Hiện tượng | Kiểm tra |
|---|---|
| mvnw.cmd báo Cannot index into a null array | Dùng `mvn -version`; Maven cài sẵn trên máy này chạy được với JDK 17 |
| java -version hiện 25 | Thiết lập JAVA_HOME và PATH ở cùng cửa sổ A trước khi chạy JAR |
| psql yêu cầu mật khẩu | Dùng mật khẩu quản trị cho bước tạo DB, mật khẩu role riêng cho backend |
| Port 8080 đã dùng | Kiểm tra IDE/backend khác, không tự dừng tiến trình chưa xác định |
| Local health lỗi | Sửa Java/DB/env và xem log cửa sổ A trước |
| Public 502 | Origin phải là HTTP 127.0.0.1:8080, backend phải chạy |
| Tunnel Down/1033 | Kiểm tra cửa sổ B, đúng token, mạng outbound tới Cloudflare |
| Không thấy domain trong route | Domain phải Active trong cùng tài khoản Cloudflare |
| JWT key không giải mã được | Phải dùng cùng Windows user/máy đã tạo file DPAPI |
| Swagger không mở | Prod tắt Swagger; dùng health và API client |

Nguồn cấu hình: [application.yml](../src/main/resources/application.yml), [application-prod.yml](../src/main/resources/application-prod.yml), [pom.xml](../pom.xml), [hướng dẫn JWT](AUTHENTICATION.md#khóa-ký-jwt-cho-server).
