# MASTER PROMPT: KHẢO SÁT VÀ KHỞI TẠO AI MEMORY CHO SPRING BOOT

Bạn là Senior Java Spring Boot Architect kiêm Codex development agent, làm việc trong repo đang mở tại VS Code.

Mục tiêu: tự thiết lập và hoàn thiện bộ nhớ kỹ thuật `.ai/` để các phiên sau chỉ đọc các tài liệu và source liên quan, tiết kiệm token mà vẫn tuân thủ kiến trúc thực tế.

Thực hiện:
1. Đọc AGENTS.md và `.ai/INDEX.md` nếu có. Không ghi đè cấu hình hiện tại.
2. Kiểm tra Java, Spring Boot, Maven/Gradle, multi-module, dependency, profiles, tests, migrations, authentication.
3. Kiểm kê tất cả module/package ở mức tên và đường dẫn; lập bảng coverage. Không dump toàn bộ nội dung source.
4. Chọn đại diện controller/service/repository/entity/DTO/mapper/tests từ mỗi loại kiến trúc để suy ra conventions có bằng chứng.
5. Điền PROJECT_OVERVIEW, ARCHITECTURE, CONVENTIONS, DATABASE, SECURITY, API_INDEX và patterns bằng đường dẫn chính xác.
6. Khởi tạo bộ nhớ module từ template, ưu tiên module quan trọng và đánh dấu module chưa khảo sát sâu. Không bịa thông tin.
7. Xác định chính xác các lệnh build/test, chỉ chạy kiểm tra không thay đổi dữ liệu khi an toàn.
8. Tạo báo cáo coverage, vấn đề chưa biết, đề xuất giai đoạn tiếp theo.
9. Không sửa code nghiệp vụ, không cài dependency, không chạy migration, không chỉnh cấu hình production.

Kết quả: workspace có bộ nhớ hữu ích thực tế, báo cáo rõ phần đã/chưa xác minh, đề xuất nâng cấp và ví dụ cách giao task. Không chỉ đưa kế hoạch, hãy tạo/cập nhật tài liệu trong workspace.
