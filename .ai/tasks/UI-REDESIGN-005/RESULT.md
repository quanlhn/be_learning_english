# UI-REDESIGN-005 (backend) — 2026-12-24

Chỉ đổi tin Telegram của câu ghép chữ. Không đổi API, database hay thư viện. Chưa commit. Phần giao diện: `fe_learning_english/.ai/tasks/UI-REDESIGN-005`.

- Tin hiện các chữ trên một dòng `h/l/n/i/a/g/d/h` và chỉ yêu cầu nhắn cả từ. Câu sắp xếp câu giữ nguyên.
- Trả lời bằng số thứ tự hoặc mã cũ vẫn được chấm. Nhận thêm "2. study"; từ dài hơn 12 chữ không còn bị từ chối.
- Thiếu hoặc thừa chữ thì nhắc dùng đủ các chữ đã cho; có dấu tiếng Việt thì nhắc tắt bộ gõ.
- Khi chỉ còn một câu ghép chữ, tin dùng đúng các chữ đã cho luôn là đáp án, kể cả "help", "skip", "sorry" (ba từ này có trong bộ câu hỏi). Tin khác vẫn được lọc như cũ, nên `help` ở câu khác vẫn nhắc `/help`.

Kiểm tra: `.\mvnw.cmd clean verify` đạt. Không gửi tin Telegram thật.
