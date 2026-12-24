# TELEGRAM-UX-002: Telegram dễ dùng hơn, không đổi schema

2026-12-24. Nguồn yêu cầu: kế hoạch đêm 24/12, mục 1. Không migration, không thư viện mới, không gọi bot thật.

1. Tin đề: mỗi câu một tin, có nút A/B/C/D cho SINGLE_CHOICE. Nội dung `sendMessage` lưu trong `telegram_outgoing.content` dưới dạng JSON có tiền tố `tg1:` (text, parse_mode, reply_markup, vị trí câu). Dòng cũ là văn bản thường và vẫn gửi được.
2. `callback_query`: kiểm tra người gửi, chat riêng, tài khoản, generation như tin nhắn. Trả `answerCallbackQuery` ngay trong phản hồi webhook, vì `method` trong bảng chỉ cho `sendMessage`/`sendAudio`.
3. Đáp án từng câu nằm trong `questions_json` (trường `answers`, vắng mặt ở dữ liệu cũ). Đủ câu mới chấm, chấm đúng một lần.
4. Tin không Reply được hiểu là trả lời đề đang mở gần nhất. Đề nhiều câu cần số câu, trừ khi chỉ còn một câu hoặc Reply đúng tin của câu.
5. Lệnh: /hoc /on /de /thongke /lich /tamdung /tieptuc /help. /hoc và /on chạy cả khi lịch tạm dừng, có giới hạn tần suất.
6. prepare() gửi số câu đang có. Không có câu nào thì báo lý do một lần cho mỗi cấu hình và lý do.
7. Thống kê: GET /api/telegram/statistics, dùng chung bộ tính với /thongke.
8. FE: cách trả lời, thống kê, danh sách lệnh.
9. Đề xuất schema: docs/TELEGRAM-SCHEMA-PROPOSAL.md.

Khóa: guard Telegram rồi đến owner. Không gọi mạng khi giữ khóa.

Tách mã: TelegramService (web API, chọn đề), TelegramQueue (hàng đợi gửi), TelegramUpdateService (webhook), và các lớp không trạng thái TelegramFormat, TelegramAnswers, TelegramCommand, TelegramStats, TelegramMessage, TelegramHtml.
