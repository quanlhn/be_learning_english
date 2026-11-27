# Hiển thị swagger.json và thử API

Cập nhật 27/11/2026. [swagger.json](swagger.json) là OpenAPI 3.1, chứa ví dụ request/response/lỗi cho các luồng 01–05. Có cả hai API `reference` được đánh dấu cần profile mẫu. File hiện có 45 thao tác; runtime bản build chuẩn có thể ít hơn vì loại reference.

## Chọn giao diện phù hợp

| Cách | Địa chỉ / file | Dùng khi |
|---|---|---|
| Swagger UI của backend local | `http://127.0.0.1:8080/swagger-ui/index.html` | Thử API thật, dùng cùng origin/Bearer token |
| Giao diện tĩnh đã kèm | [index.html](index.html), phục vụ cùng [swagger.json](swagger.json) qua HTTP | Đọc đúng file hợp nhất, chia sẻ tài liệu, không cần backend/DB |
| Cloudflare Pages | Hai file tĩnh trên hostname `pages.dev` | Xuất bản tài liệu qua HTTPS trên gói Free trong giới hạn dịch vụ |

Hai giao diện có nguồn dữ liệu khác nhau: Swagger của backend đọc `/v3/api-docs` từ controller/schema đang chạy; trang tĩnh đọc `./swagger.json`. Repository không tự phục vụ thư mục `docs/` tại `/docs/` của backend. Prod tắt Swagger/OpenAPI runtime theo [application-prod.yml](../src/main/resources/application-prod.yml).

## Mở đúng file swagger.json ở local

Trong root repository:

```powershell
python -m http.server 8090 --bind 127.0.0.1 --directory docs
```

Nếu Windows dùng Python Launcher, thay `python` bằng `py -3`; Linux/macOS thường dùng `python3`. Sau đó mở:

```text
http://127.0.0.1:8090/
```

Bạn sẽ thấy Swagger UI và số thao tác API; có thể lọc endpoint/tag, mở schema và ví dụ, tải JSON. Ctrl+C dừng server tài liệu. Không mở HTML bằng `file://`, vì trình duyệt có thể chặn fetch JSON.

Trang này dùng Swagger UI **5.34.0**, cùng phiên bản webjar đã có trong dependencies Springdoc của project khi viết hướng dẫn; CSS/JS được tải qua unpkg CDN. Cần mạng để tải hai assets này. Trang tắt Try it out, không lưu authorization và tắt remote validator; không gửi spec tới validator bên ngoài. Không cần nhập mật khẩu hay webhook secret để đọc tài liệu. [Swagger UI installation](https://swagger.io/docs/open-source-tools/swagger-ui/usage/installation/), [cấu hình supportedSubmitMethods/validatorUrl](https://swagger.io/docs/open-source-tools/swagger-ui/usage/configuration/).

Nếu cần hoạt động không có CDN, tự lưu các assets của đúng phiên bản vào thư mục site và sửa hai URL CSS/JS trong HTML thành URL local; giữ file license của thư viện. Không cần thay dependency Java để mở trang tài liệu.

## Thử API bằng access token

1. Chạy backend profile local, mở `http://127.0.0.1:8080/swagger-ui/index.html`.
2. POST `/api/auth/register` với email/mật khẩu mới hoặc POST `/api/auth/login` nếu đã có account. Không cần gọi CSRF.
3. Copy accessToken (JWT chứa UUID/email/roles) trong JSON; chọn Authorize → bearerAuth, dán chỉ chuỗi token (không thêm Bearer lần nữa). Server cần cấu hình JWT_SECRET trước khi chạy theo [AUTHENTICATION](AUTHENTICATION.md#khóa-ký-jwt-cho-server).
4. Gọi GET `/api/accounts/me`, PUT learning-preferences rồi các API học/ôn/phòng/Telegram. Swagger tự gửi Authorization: Bearer.
5. Token hết hạn/thu hồi trả 401; đăng nhập lại để nhận token mới. POST logout với token hiện tại trả 204. Chưa có refresh token.

Xem [AUTHENTICATION](AUTHENTICATION.md) để có request/response và ví dụ PowerShell. ID trong ví dụ phải thay bằng ID dữ liệu thật; action mới dùng requestId mới, retry giữ UUID/payload cũ. Webhook Telegram vẫn dùng secret server riêng.

File hợp nhất khai báo server local 127.0.0.1:8080; chọn URL môi trường phù hợp nếu đổi port/hostname. Token không tự thay đổi chính sách CORS. Trang tĩnh vẫn để tra cứu; dùng Swagger runtime hoặc API client cho thao tác thật.

## Đưa giao diện lên Cloudflare Pages

Mô hình này host **tài liệu tĩnh**. JAR và PostgreSQL được deploy riêng theo [SERVER-DEPLOYMENT](SERVER-DEPLOYMENT.md). Pages có Free plan và giới hạn sử dụng được công bố; kiểm tra lại tại thời điểm đăng ký. [Pages limits](https://developers.cloudflare.com/pages/platform/limits/).

### Chuẩn bị thư mục upload

Chỉ stage hai file cần thiết; không upload repository, `.env`, `.ai`, source hoặc JAR. PowerShell tại root:

```powershell
New-Item -ItemType Directory -Force -Path .ai/generated/swagger-site | Out-Null
Copy-Item -LiteralPath docs/index.html,docs/swagger.json -Destination .ai/generated/swagger-site
Get-ChildItem .ai/generated/swagger-site
```

Kết quả mong đợi:

```text
swagger-site/
  index.html
  swagger.json
```

Giữ hai file cùng cấp vì HTML fetch `./swagger.json`. Dùng thư mục staging này chuyên cho docs; nếu đã chứa file khác từ trước, kiểm tra và chỉ chọn hai file khi upload.

### Upload trên Dashboard

1. Đăng nhập Cloudflare → **Workers & Pages** → tạo ứng dụng Pages theo phương thức **Direct Upload / Drag and drop**.
2. Đặt tên project, ví dụ `learning-english-api-docs`.
3. Upload thư mục `.ai/generated/swagger-site` hoặc zip chứa **index.html và swagger.json ngay tại root**.
4. Deploy và mở `https://<project-name>.pages.dev/` do Cloudflare cung cấp.
5. Mở thêm `https://<project-name>.pages.dev/swagger.json` để xác nhận nhận JSON, không phải HTML 404/fallback.

Lần sau tạo deployment mới với hai file cập nhật. Direct Upload không tự theo commit Git; nếu chọn Git integration từ đầu, cấu hình build/output riêng cho site tĩnh thay vì yêu cầu Pages chạy Spring Boot. [Hướng dẫn Direct Upload chính thức](https://developers.cloudflare.com/pages/get-started/direct-upload/).

Trang đọc API vẫn hoạt động khi backend đang tắt. Các địa chỉ localhost trong `servers` là mẫu local, không biến thành địa chỉ server của người xem. Nếu muốn hiển thị hostname production, chỉnh **bản JSON trong thư mục staging**, giữ canonical [docs/swagger.json](swagger.json) có thể tái tạo từ source/test:

```json
"servers": [
  {"url": "https://api.example.com", "description": "Backend của bạn"}
]
```

Chế độ trang tĩnh không gọi API; đổi `servers` không bật Try it out và không thay chính sách CORS/cookie. Để thao tác thật, dùng local Swagger cùng origin hoặc API client có Bearer header. Không cấu hình Secrets chứa bot token/webhook secret/DB password cho Pages docs: trang này không cần chúng.

## Cập nhật Swagger khi API thay đổi

Tại root repository, chạy export test từ API/schema thật:

```powershell
.\mvnw.cmd -Preference '-Dopenapi.export=docs/swagger.json' clean verify
# Sau khi đã xuất spec đầy đủ, tạo lại JAR chuẩn trước khi deploy:
.\mvnw.cmd clean verify
```

Lệnh đầu bao gồm optional reference APIs trong file và chạy kiểm tra hợp đồng. Lệnh thứ hai không ghi đè file export nhưng tạo artifact không chứa reference. Nếu chỉ cần spec của bản chuẩn, chạy export không có `-Preference`; số endpoint khi đó sẽ khác bản hợp nhất.

Kiểm tra diff `docs/swagger.json`, stage lại hai file và publish deployment mới. Không sửa canonical JSON bằng tay để chữa sai lệch từ controller/schema/example; sửa nguồn [documentation](../src/main/java/com/learningenglish/documentation) rồi export lại. Không đưa secret hoặc request/response thật của người dùng vào ví dụ public.

## Xử lý lỗi hiển thị

| Hiện tượng | Nguyên nhân thường gặp / cách xử lý |
|---|---|
| Mở file chỉ thấy JSON | Đây là dữ liệu; mở index.html qua HTTP hoặc Swagger UI của backend |
| `Failed to fetch swagger.json` | HTML và JSON không cùng thư mục, mở file://, sai path, hoặc server trả HTML thay JSON |
| Không tải Swagger UI | Mạng/CDN bị chặn; thử truy cập assets hoặc phục vụ assets local |
| Không có nút Execute ở trang docs | Trang tĩnh là chế độ tra cứu; dùng Swagger UI của backend local để thử API |
| Execute báo CORS/mixed content | UI/API khác origin hoặc HTTPS gọi HTTP localhost; dùng cùng origin, không sửa auth policy để xử lý tạm |
| API reference trả 404 | JAR chuẩn cố ý không chứa module đó; file hợp nhất vẫn đánh dấu profile mẫu |
| Chạy prod không mở Swagger | Prod tắt runtime docs; publish site docs riêng như trên |
| Pages mở `/swagger.json` ra HTML | Kiểm tra file được upload đúng tên/vị trí và URL deploy đúng project |
