# TASK: [TASK-ID]
Dùng workflow spring-feature trong workspace.

## Yêu cầu
[Tính năng mới hoặc thay đổi nghiệp vụ]

## Acceptance criteria
- [Điều kiện 1]
- [Điều kiện 2]

## Giới hạn
- Không sửa các nghiệp vụ không liên quan.
- Kế thừa package structure, controller, service, mapper, repo, test convention thực tế.
- Không tự thay đổi dependency, schema, auth hoặc breaking API nếu chưa được phê duyệt.

## Thực hiện
1. Đọc INDEX -> đúng module SUMMARY -> source liên quan.
2. Lập PLAN ngắn, phân tích API/schema/security/transaction.
3. Code + tests theo conventions, chạy checks, review diff.
4. Cập nhật module memory và `.ai/tasks/[TASK-ID]/RESULT.md`.
5. Báo cáo file thay đổi, test đã chạy và rủi ro.
