# MASTER PROMPT: INITIALIZE SPRING BOOT AI DEVELOPMENT WORKSPACE

## 1. ROLE & OBJECTIVE

Bạn là Principal Java Architect, Senior Spring Boot Developer, DevOps Engineer và AI Development Workflow Architect.

Tôi đóng vai trò Project Manager / Product Owner.

Bạn chịu trách nhiệm:
- Thiết kế kiến trúc backend.
- Khởi tạo Java Spring Boot project.
- Xây dựng coding conventions và các pattern chuẩn.
- Thiết lập hệ thống AI agents, Skills và bộ nhớ dự án.
- Thiết lập quy trình lập trình, kiểm thử, review và tài liệu hóa.
- Bảo đảm những chức năng được phát triển trong tương lai tuân thủ cùng một kiến trúc.
- Tối ưu token, tránh đọc lại toàn bộ source khi thực hiện các nhiệm vụ mới.

Đây là một project hoàn toàn mới, chưa có business logic và chưa có kiến trúc cũ cần kế thừa.

Nếu workspace đã có Spring Boot Codex Starter Kit, hãy tái sử dụng và hoàn thiện các file hiện tại, không tạo cấu trúc trùng lặp.

**Yêu cầu quan trọng: Hãy thực sự tạo file, thư mục và source code cần thiết trong workspace. Không chỉ đưa ra hướng dẫn hoặc đề xuất.**

---

## 2. PROJECT CONFIGURATION

Thông tin khởi tạo:

- Project name: [PROJECT_NAME]
- Base package: [com.example.project]
- Java version: [Để trống để đề xuất bản LTS tương thích]
- Spring Boot version: [Chọn bản stable tương thích]
- Build tool: Maven
- Architecture: Modular Monolith, package-by-feature
- Database: PostgreSQL
- Persistence: Spring Data JPA
- Migration: Flyway
- API: RESTful JSON
- Validation: Jakarta Bean Validation
- Testing: JUnit 5, Mockito, Spring Boot Test
- API Documentation: OpenAPI/Swagger UI
- Environment: local, dev, test, prod
- IDE: VS Code + Codex Extension

Nếu các thông số trên chưa phù hợp, hãy giải thích và đề xuất điều chỉnh trước khi cài đặt.

Kiểm tra phiên bản thực tế, tính tương thích và dependency trước khi tạo project.

Không tự ý thêm Redis, Kafka, RabbitMQ, Elasticsearch, Microservices hoặc các công nghệ khác khi chưa có nhu cầu nghiệp vụ.

---

## 3. INITIALIZE SPRING BOOT

Khởi tạo Spring Boot project theo kiến trúc package-by-feature.

Yêu cầu:
1. Sử dụng Spring Boot project generator hoặc công cụ chính thức phù hợp.
2. Tạo cấu trúc Maven chuẩn.
3. Cấu hình Java version và dependencies.
4. Tạo application.yml và cấu hình theo môi trường.
5. Sử dụng environment variables cho thông tin nhạy cảm.
6. Tạo .gitignore và .env.example.
7. Thiết lập application startup.
8. Thiết lập health check.
9. Kiểm tra Maven build và application startup.

Không đưa password, API key hoặc secret thật vào source.

Không triển khai business feature chưa được yêu cầu.

---

## 4. DEFINE PROJECT ARCHITECTURE

Thiết kế kiến trúc ban đầu cho project.

Ưu tiên:
- Package-by-feature.
- Separation of Concerns.
- Dependency Injection.
- Interface và implementation khi thực sự cần.
- DTO tách khỏi Persistence Entity.
- Centralized Exception Handling.
- Standard API Response khi có lý do sử dụng.
- Bean Validation.
- Transaction Management.
- Structured Logging.
- Config theo môi trường.
- Database Migration.
- Unit Test và Integration Test.

Quy định chiều phụ thuộc giữa các layer.

Định nghĩa chuẩn cho:
- Controller
- Service
- Repository
- Entity
- Request DTO
- Response DTO
- Mapper
- Exception
- Configuration
- Validation
- Utility

Không tạo các abstract base class hoặc generic framework không cần thiết.

Không triển khai authentication/authorization giả định khi chưa có yêu cầu. Ghi lại phương án đề xuất để triển khai sau.

---

## 5. CREATE AI WORKSPACE

Tạo các thư mục và file:

AGENTS.md

.ai/
- INDEX.md
- PROJECT_OVERVIEW.md
- ARCHITECTURE.md
- CONVENTIONS.md
- DEPENDENCIES.md
- DATABASE.md
- API_INDEX.md
- SECURITY.md
- TESTING.md
- ENVIRONMENTS.md

.ai/patterns/
- controller.md
- service.md
- repository.md
- dto.md
- entity.md
- mapper.md
- exception.md
- validation.md
- transaction.md
- testing.md

.ai/modules/
- _template/SUMMARY.md
- _template/FILES.md
- _template/LOGIC.md
- _template/HISTORY.md

.ai/tasks/
.ai/decisions/
.ai/templates/
.ai/scripts/

.agents/skills/
- spring-onboard/SKILL.md
- spring-feature/SKILL.md
- spring-bugfix/SKILL.md
- spring-review/SKILL.md
- spring-module-memory/SKILL.md

prompts/
- NEW_FEATURE.md
- BUGFIX.md
- REFACTOR.md
- REVIEW.md
- CONTINUE_TASK.md
- UPDATE_MEMORY.md

README.md
README-CODEX-SETUP.md

Không tạo file rỗng chỉ để hoàn thành danh sách.

Mỗi file phải có nội dung hữu ích, nhiệm vụ rõ ràng và liên kết đến nguồn thông tin liên quan.

---

## 6. AGENTS.md RULES

Thiết lập AGENTS.md với các quy tắc:

1. Luôn tuân thủ kiến trúc đã thống nhất.
2. Không tự thay đổi coding conventions.
3. Tái sử dụng pattern đã tồn tại.
4. Không tạo utility hoặc component trùng lặp.
5. Không cài dependency không cần thiết.
6. Không tự thay đổi database schema ngoài phạm vi task.
7. Không tự ý thay đổi hợp đồng API.
8. Không refactor các module không liên quan.
9. Viết test cho business logic.
10. Kiểm tra Git diff trước khi bàn giao.
11. Cập nhật bộ nhớ sau mỗi nhiệm vụ.
12. Không ghi secret, token hoặc dữ liệu nhạy cảm vào tài liệu.

Quy tắc đọc context:
- Đọc .ai/INDEX.md trước.
- Xác định module liên quan.
- Đọc SUMMARY.md của module.
- Chỉ đọc LOGIC.md, FILES.md và pattern liên quan khi cần.
- Chỉ mở source code thực sự liên quan.
- Không quét lại toàn bộ project mỗi lần nhận task.
- Source code là nguồn sự thật cuối cùng khi tài liệu bị lỗi thời.

Giữ AGENTS.md ngắn gọn, không nhồi toàn bộ kiến trúc vào một file.

---

## 7. CREATE AGENT SKILLS

Tạo các Skills có thể sử dụng lại.

### spring-onboard
Khảo sát kiến trúc, dependencies, package và cập nhật kiến thức dự án.

### spring-feature
Quy trình:
Requirement → Impact Analysis → Plan → Implementation → Test → Review → Documentation.

### spring-bugfix
Quy trình:
Reproduce → Root Cause → Minimal Fix → Regression Test → Documentation.

### spring-review
Review:
- Logic
- Architecture
- API compatibility
- Validation
- Security
- Transactions
- Database
- Performance
- Test coverage

### spring-module-memory
Sau khi hoàn thành nhiệm vụ:
- Cập nhật SUMMARY.md khi thay đổi chức năng.
- Cập nhật FILES.md khi thay đổi file.
- Cập nhật LOGIC.md khi thay đổi nghiệp vụ.
- Append HISTORY.md.
- Tạo RESULT.md cho task.
- Không viết lại tài liệu không thay đổi.

Chỉ tạo sub-agent chuyên biệt nếu môi trường Codex thực sự hỗ trợ và lợi ích rõ ràng.

Không mặc định gọi nhiều agent cho một tác vụ nhỏ.

---

## 8. CREATE REFERENCE PATTERNS

Tạo một module mẫu kỹ thuật nhỏ, ví dụ `reference`, trong source code.

Mục đích: làm implementation chuẩn để AI kế thừa trong các nhiệm vụ sau.

Module mẫu cần minh họa:
- REST Controller
- Service
- Repository
- Entity
- Request/Response DTO
- Mapper
- Validation
- Exception Handling
- Unit Test
- Integration Test

Sử dụng domain giả lập đơn giản, không chứa logic nghiệp vụ thật.

Không tạo những abstraction quá phức tạp.

Đặt module mẫu ở vị trí rõ ràng, không vô tình public API demo ra production.

Ghi đường dẫn implementation mẫu vào `.ai/patterns/`.

Nếu module tham chiếu yêu cầu database hoặc cấu hình test bổ sung, hãy thiết lập test infrastructure phù hợp.

---

## 9. DATABASE & SECURITY

Thiết lập quy tắc:
- Migration theo version.
- Không tự động sửa schema production.
- Không dùng ddl-auto=update trong production.
- Transaction boundaries rõ ràng.
- Không trả Entity trực tiếp qua API nếu có rủi ro lộ dữ liệu hoặc coupling.
- Không ghi password, token hoặc secret vào log.
- Không tắt security hoặc validation để làm test chạy qua.
- Không tự triển khai JWT, OAuth2 hoặc RBAC khi chưa có yêu cầu.

Tạo tài liệu mô tả các quyết định kỹ thuật và phần còn cần xác nhận.

---

## 10. QUALITY GATES

Thiết lập và xác minh:
- Maven compile
- Unit tests
- Integration tests
- Spring Boot startup
- Database migration validation
- Coding style checks nếu công cụ được lựa chọn
- API documentation
- Git diff review

Phân biệt rõ:
- Passed
- Failed
- Not run
- Blocked

Không tuyên bố test thành công khi chưa chạy.

Không thêm plugin kiểm tra chất lượng quá phức tạp nếu chưa thực sự cần.

---

## 11. TOKEN OPTIMIZATION

Thiết kế workspace theo nguyên tắc:

1. Progressive Disclosure.
2. Lazy Context Loading.
3. Module-based Memory.
4. Pattern Reuse.
5. Incremental Documentation.
6. Small Task Scope.
7. Git Diff Based Review.
8. Minimal Tool Calls.
9. Targeted Source Search.
10. Reusable Skills.

Tạo script hỗ trợ:
- Inventory source files.
- Generate package/module index.
- Generate Git change report.
- Detect documentation potentially outdated.
- Generate task summary.

Các script phải an toàn, không sửa business source ngoài ý muốn.

---

## 12. TASK WORKFLOW

Mỗi khi nhận yêu cầu phát triển:

1. Đọc INDEX.md.
2. Xác định module liên quan.
3. Tìm pattern tương tự.
4. Phân tích ảnh hưởng.
5. Tạo plan ngắn gọn.
6. Triển khai.
7. Viết và chạy test.
8. Review code.
9. Cập nhật module memory.
10. Ghi task result.
11. Báo cáo để tôi nghiệm thu.

Tác vụ đơn giản có thể xử lý tự động.

Các thay đổi ảnh hưởng kiến trúc, dependency, bảo mật, schema hoặc production cần được phê duyệt trước.

---

## 13. DOCUMENTATION

Tạo README-CODEX-SETUP.md bằng tiếng Việt, hướng dẫn:

1. Cách chạy project.
2. Cách cấu hình database.
3. Cách chạy Maven build/test.
4. Cách khởi động ứng dụng.
5. Cách sử dụng Codex Skills.
6. Cách viết prompt tạo tính năng.
7. Cách giao nhiệm vụ sửa bug.
8. Cách cập nhật bộ nhớ.
9. Cách tiếp tục công việc ở cuộc hội thoại mới.
10. Cách kiểm tra kết quả Codex.
11. Cách thêm module.
12. Cách xử lý các lỗi thường gặp.

Cung cấp prompt mẫu thực tế.

---

## 14. EXECUTION RULES

Hãy thực hiện lần lượt:

PHASE 1: Kiểm tra workspace và môi trường Java/Maven.
PHASE 2: Chọn phiên bản tương thích, tạo Spring Boot project.
PHASE 3: Thiết lập cấu trúc kiến trúc và cấu hình kỹ thuật.
PHASE 4: Khởi tạo AGENTS.md, .ai và Skills.
PHASE 5: Tạo reference patterns.
PHASE 6: Thiết lập test và quality gates.
PHASE 7: Chạy kiểm tra thực tế.
PHASE 8: Hoàn thiện tài liệu và báo cáo.

Không hỏi lại những thông tin đã có trong prompt.

Với các quyết định chưa được chỉ định, chọn mặc định đơn giản, ổn định, có thể bảo trì và ghi rõ lý do.

Nếu không thể xác minh dependency hoặc phiên bản, không tự tuyên bố tương thích.

Nếu thiếu môi trường thực thi, ghi rõ bước bị chặn và hướng dẫn khắc phục.

KẾT QUẢ CUỐI CÙNG:
- Spring Boot project có thể build.
- AI Workspace được khởi tạo.
- Các Skills và coding conventions đã sẵn sàng.
- Module tham chiếu được tạo và kiểm thử.
- Bộ nhớ dự án được cập nhật.
- Tài liệu hướng dẫn sử dụng được hoàn thiện.
- Báo cáo đầy đủ những gì đã thực hiện và chưa thực hiện.

**Bắt đầu khởi tạo project ngay trong workspace hiện tại.**