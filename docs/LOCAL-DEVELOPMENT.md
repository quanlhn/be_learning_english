# Chạy project ở local

Cập nhật 27/11/2026. Các lệnh PowerShell chạy tại thư mục chứa `pom.xml`. Để chạy ứng dụng cần PostgreSQL; bộ kiểm thử mặc định dùng H2 trong test scope, không cần PostgreSQL/Docker.

## 1. Chuẩn bị công cụ

| Công cụ | Cách dùng trong project |
|---|---|
| JDK 17 | Bản Java mục tiêu trong [pom.xml](../pom.xml); dùng JDK 17 cho cả build và chạy để dễ tái lập |
| Maven Wrapper | Windows `./mvnw.cmd`, Linux/macOS `sh mvnw`; lần đầu cần mạng để tải Maven 3.9.16 và dependencies |
| PostgreSQL + psql hoặc pgAdmin | Chạy database local và nhập SQL mẫu; không cần dùng tài khoản admin cho ứng dụng |
| Git | Checkout/source diff; lấy source từ repository của bạn |
| Python 3, tùy chọn | Chạy trang tài liệu Swagger tĩnh; không phải dependency của backend |

Trong PowerShell:

```powershell
java -version
.\mvnw.cmd -version
```

Kiểm tra output Maven có Java 17. Nếu PATH đang trỏ JDK khác, điều chỉnh theo đường dẫn JDK 17 **thực tế trên máy**:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
.\mvnw.cmd -version
```

Có thể dùng `mvn` nếu đã cài đúng Maven; wrapper giúp chọn phiên bản nhất quán. Linux/macOS đặt JAVA_HOME theo bản cài của bạn rồi dùng `sh mvnw` cho các lệnh phía dưới.

## 2. Tạo database local

Cài PostgreSQL bằng bộ cài/package manager phù hợp hệ điều hành, bật dịch vụ, rồi mở psql với tài khoản quản trị:

```text
psql -h 127.0.0.1 -U postgres -d postgres
```

Trong psql, dùng **database mới dành cho project local**:

```sql
CREATE ROLE learning_english LOGIN;
\password learning_english
CREATE DATABASE learning_english OWNER learning_english;
\q
```

Lệnh `\password` hỏi mật khẩu, không cần ghi mật khẩu vào SQL/history. Nếu role/database đã có thì dùng lại và bỏ qua phần tạo; không drop dữ liệu để chạy lại hướng dẫn. pgAdmin có thể tạo Login Role và Database với owner tương ứng thay cho psql.

Kiểm tra kết nối bằng user ứng dụng:

```text
psql -h 127.0.0.1 -U learning_english -d learning_english -c "SELECT current_database(), current_user;"
```

Ứng dụng chạy Flyway nên user này phải có quyền tạo bảng/index trong schema của database đó. Dùng DB do role ứng dụng sở hữu như ví dụ để tránh cấp quyền admin.

## 3. Export cấu hình và chạy

PowerShell:

```powershell
$env:SPRING_PROFILES_ACTIVE = 'local'
$env:SERVER_ADDRESS = '127.0.0.1'
$env:SERVER_PORT = '8080'
$env:DB_URL = 'jdbc:postgresql://127.0.0.1:5432/learning_english'
$env:DB_USERNAME = 'learning_english'
$localDbCredential = Get-Credential -UserName $env:DB_USERNAME -Message 'Mật khẩu PostgreSQL local'
$env:DB_PASSWORD = $localDbCredential.GetNetworkCredential().Password
# Tạo khóa cho phiên local; giữ/nạp lại cùng khóa khi restart để giữ JWT còn hiệu lực.
$jwtKeyBytes = New-Object byte[] 32
$jwtRng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$jwtRng.GetBytes($jwtKeyBytes)
$jwtRng.Dispose()
$env:JWT_SECRET = [Convert]::ToBase64String($jwtKeyBytes)
$env:TELEGRAM_ENABLED = 'false'
.\mvnw.cmd spring-boot:run
```

Linux/macOS với Bash:

```bash
export SPRING_PROFILES_ACTIVE=local
export SERVER_ADDRESS=127.0.0.1
export SERVER_PORT=8080
export DB_URL='jdbc:postgresql://127.0.0.1:5432/learning_english'
export DB_USERNAME=learning_english
read -r -s -p 'Mật khẩu PostgreSQL local: ' DB_PASSWORD
printf '\n'
export DB_PASSWORD
export JWT_SECRET="$(openssl rand -base64 32)"
export TELEGRAM_ENABLED=false
sh mvnw spring-boot:run
```

JWT_SECRET phải là Base64 của ít nhất 32 byte ngẫu nhiên; xem [quản lý khóa JWT](AUTHENTICATION.md#khóa-ký-jwt-cho-server). Lệnh trên tạo khóa local mới mỗi lần chạy; không chạy lại nếu muốn giữ hiệu lực token cũ.

Giữ terminal chạy Maven. Mở terminal khác để kiểm tra; terminal mới không tự có các biến vừa export. Khi restart ở terminal khác, nạp lại cấu hình cần thiết.

Spring **không tự load** [`.env.example`](../.env.example) hay `.env`; chỉ copy file sẽ chưa đủ. IDE có thể cấu hình Environment variables và active profile `local` trong Run Configuration; không commit cấu hình IDE chứa secret.

Lần đầu khởi động sẽ áp dụng migration tới V8, tạo schema account/learning/review/match/telegram. Nếu DB có phiên bản mới hơn source hoặc checksum khác, xử lý source/migration đúng phiên bản; không dùng `ddl-auto=update` hoặc sửa checksum để bỏ qua.

## 4. Kiểm tra ứng dụng

Trong trình duyệt hoặc PowerShell:

```powershell
Invoke-RestMethod http://127.0.0.1:8080/actuator/health
```

Kết quả mong đợi: `{"status":"UP"}`. Đây là health endpoint được cấu hình, không phải bằng chứng có sẵn giáo trình hoặc đã gửi Telegram thành công.

| URL | Công dụng |
|---|---|
| `http://127.0.0.1:8080/swagger-ui/index.html` | Swagger UI của backend local, có thể thử API |
| `http://127.0.0.1:8080/v3/api-docs` | OpenAPI runtime từ controller/schema thật |
| `http://127.0.0.1:8080/api/auth/login` | POST email/password để lấy access token |

Dùng thống nhất `127.0.0.1` khi thử API để URL server trong Swagger khớp backend. Trang `/` có thể trả 401 vì đây là backend và chưa có Angular; dùng health hoặc Swagger UI để kiểm tra.

## 5. Đăng ký, chọn cấp độ và nhập nội dung mẫu

Thực hiện trên Swagger UI theo [hướng dẫn thao tác](SWAGGER-UI.md#thử-api-bằng-access-token):

1. POST `/api/auth/register` với email/mật khẩu test; hoặc POST `/api/auth/login` nếu đã có account. Không cần cookie/CSRF.
2. Copy accessToken từ response, bấm Authorize của Swagger và dán token vào bearerAuth. Mọi API riêng tư sau đó nhận Authorization: Bearer.
3. PUT `/api/accounts/me/learning-preferences` để chọn cấp độ:

```json
{"defaultLevel":"B2","areaLevels":{"READING":"C1"}}
```

4. Danh mục mới có thể rỗng. Sau Flyway, đọc [SQL mẫu](../examples/README.md) rồi nhập một lần vào DB local/test scratch:

```powershell
psql -h 127.0.0.1 -U learning_english -d learning_english -v ON_ERROR_STOP=1 -f examples/learning-content.sql
```

SQL chứa ví dụ Vocabulary B2 và Reading C1; không chạy trên production. Nhập lặp sẽ vướng ID cố định thay vì ghi đè lịch sử. Dùng GET `/api/learning/lessons?area=VOCABULARY` hoặc `area=READING` để lấy ID bài thực tế rồi bắt đầu lượt học với UUID `requestId` mới.

Một số nguyên tắc khi tích hợp client:

- API dùng Bearer access token, không có cookie/CSRF hoặc refresh token. Xem [AUTHENTICATION](AUTHENTICATION.md) để xử lý hạn dùng và logout.
- Position của câu trên API bắt đầu từ 1. UUID/ID trong Swagger chỉ minh họa; dùng ID từ response thực.
- Sinh UUID mới cho thao tác mới; giữ cùng UUID/payload khi retry thao tác đó. Đổi payload dưới UUID đã dùng gây 409.
- Câu sai đã chấm cập nhật Ôn tập. Chơi cùng bạn cần đủ nội dung được duyệt theo cấu hình phòng. Telegram bật riêng theo [TELEGRAM-SETUP](TELEGRAM-SETUP.md).

## 6. Build, test và chạy JAR

```powershell
# Unit + integration tests mặc định dùng H2; tạo JAR chuẩn:
.\mvnw.cmd clean verify
# Chạy JAR sau khi đã export các biến ở bước 3:
java -jar target/be-learning-english-0.0.1-SNAPSHOT.jar
```

JAR chứa web server nhúng, không cần cài Tomcat riêng. Chỉ chạy một tiến trình trên port 8080; dừng `spring-boot:run` bằng Ctrl+C trước khi chạy JAR.

```powershell
# Thêm ví dụ kỹ thuật reference để phát triển/test:
.\mvnw.cmd -Preference clean verify
# Trở lại JAR chuẩn trước khi deploy:
.\mvnw.cmd clean verify
```

`test` chỉ chạy unit tests; `verify` chạy thêm integration tests. Profile Maven `reference` thêm source mẫu; profile Spring `reference` bật bean mẫu ngoài prod. Không deploy artifact build bằng `-Preference`. H2 chỉ nằm trong test scope; không dùng profile `test` để thay PostgreSQL cho JAR chạy thực.

Chạy kiểm chứng PostgreSQL với `TEST_DB_URL`, `TEST_DB_USERNAME`, `TEST_DB_PASSWORD` của **database test riêng** theo [TESTING](../.ai/TESTING.md). Lệnh đó áp dụng migration và ghi fixtures; không dùng DB local đang chứa dữ liệu cần giữ hay DB production.

## 7. Lỗi thường gặp

| Lỗi | Xử lý |
|---|---|
| Java/Maven dùng bản khác | Kiểm tra `java -version`, `mvnw.cmd -version`, JAVA_HOME trong đúng terminal |
| `DB_URL` chưa resolve | Export biến; `.env` không tự được load |
| Connection refused / password authentication failed | Kiểm tra PostgreSQL đang chạy, port, database, user và mật khẩu |
| `psql` không nhận lệnh | Thêm thư mục bin PostgreSQL vào PATH hoặc dùng pgAdmin/đường dẫn psql thực tế |
| Port 8080 bị chiếm | Dừng tiến trình cũ hoặc đổi SERVER_PORT; khi đổi port cần đổi URL server dùng để thử API |
| Swagger 404 | Dùng profile `local`; base/prod tắt docs; `/docs/swagger.json` chưa được backend phục vụ |
| 401 | Đăng nhập, gửi Bearer token còn hạn/chưa thu hồi |
| 403 | Kiểm tra quyền của thao tác; Bearer API không cần CSRF |
| Danh mục rỗng | Kiểm tra nội dung đã nhập, approved/published, area/level trùng bộ lọc |
| 409 NO_DUE_ITEMS | Chưa có câu sai hoặc chưa đến hạn; GET `/api/review/summary` để xem trạng thái |
| Flyway/Hibernate validation lỗi | Kiểm tra đúng DB và source revision; giữ migration đã áp dụng nguyên vẹn |

Source đối chiếu: [pom](../pom.xml), [base config](../src/main/resources/application.yml), [local config](../src/main/resources/application-local.yml), [security](../src/main/java/com/learningenglish/account/security/SecurityConfiguration.java).
