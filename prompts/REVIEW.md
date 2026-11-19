# Review

Dùng `$spring-review`, chỉ đọc. Phạm vi: [diff/base commit/files/task]. Đọc `.ai/INDEX.md`, module SUMMARY và source/tests liên quan. Ưu tiên lỗi có thể tái hiện: logic, validation, auth, transaction, migration, API compatibility, query/performance và thiếu test quan trọng. Trả findings theo mức độ, file/line và tác động cụ thể; phân biệt suy đoán với bằng chứng. Không tự sửa code, không chạy migration production, không coi docs là bằng chứng test pass. Nếu chưa có Git, review danh sách file được chỉ định và ghi giới hạn đó.
