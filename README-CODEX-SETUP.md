# Hướng dẫn project và Codex

Access token hiện dùng JWT ký HS256 chứa UUID/email/roles; cấu hình JWT_SECRET bắt buộc trước khi chạy. Xem [hướng dẫn JWT](docs/AUTHENTICATION.md).

Auth cập nhật 27/11/2026: [access token](docs/AUTHENTICATION.md), không dùng session cookie/CSRF, chưa có refresh token.

Hướng dẫn vận hành cập nhật 27/11/2026 ở [docs/README.md](docs/README.md): chạy local, deploy Ubuntu + Cloudflare Tunnel và hiển thị/publish file Swagger trên Pages. Các phần dưới giữ hướng dẫn workspace/Codex và lịch sử khởi tạo.

Cập nhật luồng 05 ngày 2026-11-20: [hướng dẫn Telegram](docs/TELEGRAM-SETUP.md), [API/RESULT](.ai/tasks/TELEGRAM-001/API.md), [Swagger hợp nhất](docs/swagger.json). Telegram mặc định tắt, dùng env token/username/webhook secret ở server; không thêm dependency. Flyway mới nhất V7. Các ghi chú luồng trước bên dưới giữ lịch sử setup.

Cập nhật 2026-11-19, task INIT-001. Project đã được khởi tạo; `.ai/INDEX.md` trỏ đến source thực tế. Java 17, Spring Boot 3.5.16, Maven, PostgreSQL/JPA/Flyway; kiến trúc modular monolith/package-by-feature. Tên `be-learning-english`, package `com.learningenglish` lấy từ workspace. Đã có tài khoản/chọn cấp độ theo luồng 01 SRS; xem [API/client guide](.ai/tasks/ACCOUNT-001/API.md), [RESULT](.ai/tasks/ACCOUNT-001/RESULT.md).

Module luồng 02 đã có: [API/client guide](.ai/tasks/LEARNING-001/API.md), [báo cáo](.ai/tasks/LEARNING-001/RESULT.md). Sau đăng nhập/chọn cấp độ, dùng GET `/api/learning/lessons?area=VOCABULARY`; POST bắt đầu bài với UUID requestId, nộp từng câu và GET continue/result. Nội dung production không tự nạp; [SQL mẫu](examples/README.md) chỉ nhập thủ công vào DB scratch sau V3. Media thật/ghi âm và giao diện thuộc client/nội dung được cung cấp riêng.

Luồng 03/04 đã triển khai: [API/client guide](.ai/tasks/REVIEW-MATCH-001/API.md), [báo cáo](.ai/tasks/REVIEW-MATCH-001/RESULT.md). GET `/api/review/summary` xem đến hạn; POST `/api/review/sessions` chốt lượt ôn. POST `/api/matches/rooms` tạo phòng, join bằng code, ready/start rồi poll theo serverTime/deadline. Lịch ôn cấu hình qua `app.review.*`; job kết thúc trận dùng `app.matches.tick-delay` mặc định 1000ms. Không thêm dependency; bot Telegram thuộc luồng 05.

## 1. Toolchain

Mở terminal tại root. Maven máy này dùng JDK 17.0.12, trong khi `java` trên PATH trỏ Java 25. Kiểm tra bằng `java -version` và `mvn -version`. Có thể đặt Java cho terminal hiện tại:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
.\mvnw.cmd -version
```

Wrapper chính thức tải Maven 3.9.16 lần đầu, cần mạng. Nếu Maven 3.9.16 đã cài, có thể thay `.\mvnw.cmd` bằng `mvn` trong các lệnh dưới. Linux/macOS: `sh mvnw ...`. Không cần cài thêm framework. [Lý do chọn phiên bản](.ai/decisions/0001-bootstrap.md), [dependencies](.ai/DEPENDENCIES.md).

## 2. Database và chạy ứng dụng

Chuẩn bị PostgreSQL và database local `learning_english` cùng tài khoản riêng bằng công cụ quản trị bạn đang dùng. Không dùng tài khoản production. Project không tự cài/start PostgreSQL hoặc Docker. Copy `.env.example` để tham khảo; Spring không tự đọc `.env`, cần export vào terminal:

```powershell
$env:SPRING_PROFILES_ACTIVE = 'local'
$env:DB_URL = 'jdbc:postgresql://localhost:5432/learning_english'
$env:DB_USERNAME = 'learning_english'
$credential = Get-Credential -UserName $env:DB_USERNAME -Message 'Nhập mật khẩu database local'
$env:DB_PASSWORD = $credential.GetNetworkCredential().Password
.\mvnw.cmd spring-boot:run
```

Ứng dụng bind `127.0.0.1:8080`. Đổi port bằng `SERVER_PORT`. Health: `/actuator/health`, OpenAPI: `/v3/api-docs`, Swagger: `/swagger-ui/index.html`. Profile `prod` tắt API docs và dùng JSON log; không triển khai production trong task này. Flyway quản lý migration, Hibernate chỉ `validate`, không tự sửa schema. Main V2/V3 tạo schema tài khoản, cấp độ, bài học/lượt làm và inbox ôn tập; chỉ chạy với DB local/test đã cấu hình, không áp dụng production từ task này. Không log/commit mật khẩu.

V4 mở rộng lịch sử/lượt ôn; V5 Java backfill lịch sử lỗi web cũ; V6 tạo phòng đấu. V1–V3 giữ nguyên. Flyway áp dụng các migration mới khi chạy với DB local/test; task không chạy migration production.

## 3. Build và tests

```powershell
.\mvnw.cmd clean compile
.\mvnw.cmd -Preference clean verify
.\mvnw.cmd clean verify
```

`test` chạy unit tests (*Test); `verify` chạy cả integration tests (*IT). Bộ reference dùng JUnit 5/Mockito, Spring Boot/MockMvc, H2 và Flyway, không cần Docker. Lệnh cuối tạo `target/be-learning-english-0.0.1-SNAPSHOT.jar` không chứa code/schema mẫu; chạy bằng `java -jar target/be-learning-english-0.0.1-SNAPSHOT.jar` sau khi export DB_* và profile. Luôn `clean` khi chuyển Maven profile để tránh class/resources cũ.

Kiểm chứng PostgreSQL thực: chuẩn bị database test riêng có thể chứa dữ liệu mẫu, export `TEST_DB_URL`, `TEST_DB_USERNAME`, `TEST_DB_PASSWORD`, rồi chạy:

```powershell
.\mvnw.cmd -Preference '-Dspring.profiles.include=postgres-test' clean verify
```

Lệnh này áp dụng migration và ghi sample vào DB test; không trỏ vào DB dev/prod. H2 pass không thay thế PostgreSQL pass. Chi tiết gate và bằng chứng: [.ai/TESTING.md](.ai/TESTING.md), [RESULT](.ai/tasks/INIT-001/RESULT.md).

Kết quả hiện tại: **104 tests chuẩn, 112 tests reference đều pass**, gồm HTTP thật hai phiên người dùng, deadline/retry/rollback/concurrency và nâng cấp DB V3 -> V6. PostgreSQL chưa kiểm chứng do không có DB test. [Kết quả luồng 03/04](.ai/tasks/REVIEW-MATCH-001/RESULT.md).

## 4. Module mẫu kỹ thuật

Source trong `src/reference`, tests trong `src/reference-test`, tách khỏi bản build chuẩn. Maven `-Preference` đưa mẫu vào classpath; Spring `reference` bật beans và migration mẫu ngoài prod. Muốn chạy demo PostgreSQL, dùng DB scratch riêng với DB_* rồi:

```powershell
.\mvnw.cmd -Preference clean compile spring-boot:run '-Dspring-boot.run.profiles=local,reference'
```

API reference hiện yêu cầu session LEARNER và CSRF như API tài khoản. Đăng ký/đăng nhập qua `/api/auth/*`, lấy lại token từ `/api/auth/csrf` trước khi thay đổi dữ liệu. [Handshake](.ai/tasks/ACCOUNT-001/API.md).

`POST /api/reference/items` với `{"name":"Sample"}` trả 201/Location; `GET /api/reference/items/{id}` trả DTO hoặc 404. Validation name không trống, tối đa 120 ký tự; trim trước khi lưu. Không deploy reference artifact. [Module memory](.ai/modules/reference/SUMMARY.md) và [.ai/patterns](.ai/patterns/README.md) là mẫu kế thừa.

## 5. Dùng Codex Skills

Mở workspace bằng Codex. Đọc AGENTS.md và `.ai/INDEX.md` trước; các skill project nằm trong `.agents/skills/`. Gọi `$spring-feature`, `$spring-bugfix`, `$spring-review`, `$spring-onboard` hoặc `$spring-module-memory`. Nếu phiên Codex chưa discover skill mới, mở lại phiên hoặc yêu cầu đọc đúng đường dẫn SKILL.md. Skill nằm trong project, không cần cài global.

Không mặc định chạy nhiều agent. Chỉ đọc SUMMARY module và source liên quan; source/test là nguồn sự thật khi memory cũ.

## 6. Giao tính năng, bug và review

Prompt thực tế:

```text
Dùng $spring-feature, TASK VOCAB-001. Tạo module vocabulary cho người học,
gồm thêm và xem từ vựng. Trước khi code, ghi PLAN với DTO/API, validation,
schema, quyền truy cập và tác động; liệt kê điểm cần phê duyệt.
Tiêu chí: không lộ Entity, có test lỗi input/không tìm thấy và migration;
không triển khai auth khi chưa thống nhất access policy. Cập nhật RESULT/memory.
```

```text
Dùng $spring-bugfix, TASK BUG-001. Với bản build reference local đã đăng nhập LEARNER và có CSRF hợp lệ,
POST /api/reference/items có name chỉ chứa khoảng trắng phải trả 400
và errors[].field=name. Nếu thực tế khác, tái hiện, tìm nguyên nhân,
sửa tối thiểu, thêm regression test và báo lệnh test/kết quả.
```

Dùng [NEW_FEATURE](prompts/NEW_FEATURE.md), [BUGFIX](prompts/BUGFIX.md), [REFACTOR](prompts/REFACTOR.md), [REVIEW](prompts/REVIEW.md). Các prompt đánh số cũ được giữ lại. Task mới cần ID và tiêu chí nghiệm thu rõ ràng; schema, auth, API breaking, dependency/infra thay đổi cần được cho phép trong phạm vi task đó.

## 7. Bộ nhớ và tiếp tục hội thoại

Yêu cầu: `Dùng $spring-module-memory cập nhật module reference cho TASK-ID; chỉ cập nhật nội dung thay đổi, liên kết source/test và kết quả đã chạy.` Không chép source vào memory. Thêm feature mới: tạo package domain, triển khai theo patterns, tạo SUMMARY/FILES/LOGIC/HISTORY từ `.ai/modules/_template`, đăng ký INDEX.

Hội thoại mới: `Tiếp tục INIT-001. Đọc .ai/INDEX.md, PLAN.md và RESULT.md của task; kiểm tra source/diff hiện tại rồi chỉ làm phần còn thiếu.` Xem [CONTINUE_TASK](prompts/CONTINUE_TASK.md), [UPDATE_MEMORY](prompts/UPDATE_MEMORY.md).

## 8. Script và nghiệm thu

Python 3.11+ chỉ dùng standard library. Máy này có Python 3.11.9 nhưng pyenv chưa chọn version; dùng `pyenv local 3.11.9` nếu muốn tự cấu hình, hoặc gọi trực tiếp executable đã cài. Lệnh mẫu khi `python` đã hoạt động:

```powershell
python .ai/scripts/repo_inventory.py
python .ai/scripts/module_index.py
python .ai/scripts/check_memory.py
python .ai/scripts/task_summary.py
python .ai/scripts/git_change_report.py --task TASK-002 --base HEAD
```

Các helper chỉ xuất báo cáo, không sửa source nghiệp vụ. Git report cần repository và base commit có thật; workspace ban đầu chưa có `.git`, Codex không tự init/commit. Inventory/index không đọc nội dung source; check_memory chỉ cảnh báo theo thời gian sửa file và có thể bỏ sót. Xem RESULT, report Surefire/Failsafe, diff, migration và source trước khi nghiệm thu; không coi tài liệu là bằng chứng test pass.

## 9. Lỗi thường gặp

- Không tải dependency/wrapper: kiểm tra mạng/proxy/quyền truy cập Maven Central; không đổi version ngẫu nhiên.
- Java/Maven khác phiên bản: kiểm tra JAVA_HOME, PATH và output `mvn -version` trong đúng terminal.
- Thiếu DB_* hoặc connection refused: export đủ biến và kiểm tra PostgreSQL/database/tài khoản; test H2 không cần DB local.
- Docker daemon không chạy: H2 suite vẫn chạy; kiểm chứng PostgreSQL dùng DB test có sẵn, không tự cài Docker.
- Schema validation/Flyway checksum lỗi: kiểm tra đúng DB và migration; không dùng ddl-auto=update, không sửa file đã áp dụng.
- 401: đăng nhập lại, giữ đích hợp lệ bằng `returnTo`. 403 CSRF_INVALID: lấy lại token tại `/api/auth/csrf`, gửi đúng header và session. Prod cần HTTPS cho cookie Secure.
- API mẫu 404: kiểm tra cả Maven `-Preference` và Spring `reference`; dưới prod API luôn tắt.
- Đổi profile nhưng còn class mẫu: build lại `clean verify` không `-Preference` trước khi tạo artifact chuẩn.
- `python` báo chưa chọn version: chọn interpreter cục bộ hoặc dùng đường dẫn Python 3.11.9.
- Git report lỗi: cần Git repository/base commit. Không tuyên bố diff review bằng Git khi chưa có Git.
