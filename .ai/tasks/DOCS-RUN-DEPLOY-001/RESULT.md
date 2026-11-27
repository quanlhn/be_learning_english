# DOCS-RUN-DEPLOY-001 — kết quả tài liệu vận hành

Hoàn tất 2026-11-27. [PLAN](PLAN.md). Đọc cấu hình/source thật và đối chiếu tài liệu chính thức Cloudflare/Swagger/Spring Boot trước khi viết. Git worktree ban đầu sạch.

## Bàn giao

- [docs/README.md](../../../docs/README.md): lộ trình sử dụng source, bản đồ module/config/database/test, liên kết hướng dẫn chi tiết.
- [LOCAL-DEVELOPMENT.md](../../../docs/LOCAL-DEVELOPMENT.md): JDK 17/Maven Wrapper, PostgreSQL role/database, env PowerShell/Bash, start/health, session/CSRF, nhập SQL mẫu scratch DB, build/JAR/tests và xử lý lỗi.
- [SERVER-DEPLOYMENT.md](../../../docs/SERVER-DEPLOYMENT.md): phân biệt chi phí Cloudflare/server, demo Quick Tunnel, JAR chuẩn, Ubuntu/PostgreSQL, env ngoài Git, systemd app/tunnel token-file, HTTPS hostname, prod cookies/docs, Telegram, backup/nâng cấp/rollback tương thích.
- [SWAGGER-UI.md](../../../docs/SWAGGER-UI.md): Swagger runtime so với file tĩnh, cách mở UI, thử API cùng origin/cookie/CSRF, stage hai file lên Cloudflare Pages, export tái lập và xử lý lỗi.
- [docs/index.html](../../../docs/index.html): viewer OpenAPI tĩnh dùng Swagger UI 5.34.0 từ CDN (cùng phiên bản webjar hiện có), tải swagger.json cùng origin, tắt Try it out/persisted auth/remote validator. Không thêm dependency backend.
- README/setup/AI index/platform SUMMARY/HISTORY trỏ tới hướng dẫn mới. Không thay code/config/schema/auth/dependencies hoặc canonical swagger.json.

Cloudflare Pages host được phần tĩnh; Tunnel đưa HTTPS về một JVM/PostgreSQL đang chạy trên máy riêng. Quick Tunnel chỉ tạm thời; bảng giá Containers hiện yêu cầu Workers Paid. Hướng dẫn không hứa một máy JVM/database managed miễn phí. Nguồn chính thức được liên kết tại từng phần và xác minh ngày 2026-11-27.

## Kiểm tra đã chạy

| Check/lệnh | Kết quả |
|---|---|
| `python .ai/generated/validate-operator-docs.py` (gọi Python 3.11.9 thực tế bằng đường dẫn interpreter) | PASS: 104 local links / 7 Markdown files, balanced fences, HTML asset paths, unchanged canonical Swagger, OpenAPI 3.1/45 operations |
| `node --check .ai/generated/docs-run-deploy/viewer.js` (do script trên gọi) | PASS: cú pháp JavaScript inline trong viewer |
| HTTP smoke bằng Python ThreadingHTTPServer trên loopback port tự cấp | PASS: `/` trả HTML 200, `/swagger.json` trả application/json 200 và JSON khớp file; server đóng sau kiểm tra |
| `curl.exe --head --location --max-time 20 --silent --show-error --write-out 'HTTP_STATUS=%{http_code}' https://unpkg.com/swagger-ui-dist@5.34.0/swagger-ui-bundle.js` | PASS: HTTP 200, JavaScript content-type |
| Lệnh HEAD tương tự cho `swagger-ui.css` | PASS: HTTP 200 |
| `git -c core.autocrlf=false diff --check` | PASS: không lỗi whitespace |

Evidence HTTP/links/JS: `.ai/generated/docs-run-deploy/validation.json`; script chỉ đọc spec/source và dùng server tạm local, không gọi API nghiệp vụ. Initial curl sandbox không kết nối Internet; HEAD sau đó chạy với quyền mạng và thành công. Web browsing không đọc được URL CDN có ký tự @, vì vậy xác minh trực tiếp bằng HEAD thay thế.

## Không chạy và giới hạn

- Không chạy lại Maven/JUnit vì task chỉ đổi docs và static viewer; các số test của task trước không phải kết quả mới ở task này.
- Không cài packages, tạo role/DB/server, chạy migration, đăng nhập Cloudflare, mở tunnel thực, upload Pages hoặc kích hoạt Telegram. Các lệnh trong guide để người vận hành chạy trên môi trường của họ.
- Chưa kiểm tra render bằng trình duyệt đầy đủ; đã kiểm tra HTML/JS/JSON qua HTTP và URL CDN. Viewer cần Internet để tải hai assets hoặc người vận hành tự phục vụ assets local.
- Không khẳng định triển khai PostgreSQL/systemd/Cloudflare đã chạy thành công; template cần thay host/user/password/domain, kiểm tra mạng và điều kiện gói dịch vụ trước khi áp dụng.

Đã rà diff để loại thay đổi ngoài phạm vi. Các trang tài liệu có ngày xác minh và source links; platform runtime không đổi nên không viết lại FILES/LOGIC hay memory các domain khác.
