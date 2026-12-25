# SPEAKING-006 (backend) — 2026-12-25

Kế hoạch: `SPEECH-PLAN.md` ở thư mục cha, làm theo mục 15. Chưa commit, chưa deploy. Chưa có agent khác xem lại code.

- V19: bài nghe tự tạo, tiến độ từng câu, lựa chọn đồng ý, bản thu không cần lượt làm bài.
- API mới: `/api/shadowing/library`, `/api/listening/sets`, `/api/listening/practice`, `/api/speech/capabilities`, `/api/speech/consents/{purpose}`.
- Azure: phải có đồng ý mới tạo job, worker kiểm lại trước khi gọi. Rút đồng ý thì hủy job đang chờ.
- Trần dung lượng: 60 MB mỗi người, 200 MB tổng.

Khác kế hoạch: tiến độ ghi ở `/api/listening/practice` thay vì `/api/speech/practice`; phần đồng ý nằm trong module `shadowing`; thêm trần 100 lần tạo bài mỗi ngày.

Kiểm tra: `verify` đủ bộ 119 unit và 223 tích hợp, 0 lỗi (H2). `SpeakingMigrationIT` đạt trên PostgreSQL 18 tạm. Ứng dụng thật chạy được trên bản sao CSDL thật, tự lên từ V18 tới V19. Chưa thử: Azure với key thật, bản BE cũ chạy trên CSDL đã lên V19.
