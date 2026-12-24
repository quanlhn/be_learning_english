# Đề xuất schema cho Telegram

Trạng thái: **đã duyệt và đã viết thành V17** ngày 24/12/2026; hành vi hiện tại xem [TELEGRAM-SETUP](TELEGRAM-SETUP.md). Khác đề xuất ở một điểm: sau khi chấm, nút giữ dấu ✓ thay vì bị gỡ, để không gửi thêm tới 10 lệnh sửa cùng lúc với kết quả. Phần dưới giữ làm hồ sơ. Viết ngày 24/12/2026, khi migration mới nhất là V16.

## Vì sao cần đổi schema

| Muốn có | Đang vướng ở V7 |
|---|---|
| 2 câu, hoặc tối đa 10 câu mỗi lượt | `question_count IN (1,3,4,5)` |
| Nhiều giờ gửi trong một ngày | `local_time` chỉ chứa một giờ (`VARCHAR(8)`) |
| Nhắc khi đề chưa làm | Không có chỗ lưu thời gian nhắc và dấu đã nhắc |
| Giờ yên lặng | Không có cột |
| Đánh dấu nút đã chọn trong khung chat | `method` chỉ cho `sendMessage`, `sendAudio` |

Riêng `/hoc 2` và `/on 2` đã chạy được, vì số câu của đề tự lấy không lưu trong bảng lịch.

## SQL

Khi duyệt, chép khối này vào `src/main/resources/db/migration/V17__extend_telegram_schedule.sql`. Nếu V17 đã có, dùng số tiếp theo. Không sửa V7. CHECK trong V7 không có tên và mỗi hệ CSDL tự đặt một tên khác, nên SQL thay cột rồi đổi tên thay vì xóa ràng buộc theo tên.

```sql
-- 1 to 10 questions per run.
ALTER TABLE telegram_schedule ADD COLUMN question_count_new INTEGER;
UPDATE telegram_schedule SET question_count_new = question_count;
ALTER TABLE telegram_schedule ALTER COLUMN question_count_new SET NOT NULL;
ALTER TABLE telegram_schedule DROP COLUMN question_count;
ALTER TABLE telegram_schedule RENAME COLUMN question_count_new TO question_count;
ALTER TABLE telegram_schedule ADD CONSTRAINT ck_telegram_schedule_questions CHECK (question_count BETWEEN 1 AND 10);

-- Up to 6 comma-separated times, for example 07:00,12:30,20:30. Existing single times stay valid.
ALTER TABLE telegram_schedule ALTER COLUMN local_time SET DATA TYPE VARCHAR(60);

-- One reminder per lesson, and hours without messages. NULL means off.
ALTER TABLE telegram_schedule ADD COLUMN reminder_minutes INTEGER;
ALTER TABLE telegram_schedule ADD CONSTRAINT ck_telegram_schedule_reminder
    CHECK (reminder_minutes IS NULL OR reminder_minutes BETWEEN 30 AND 720);
ALTER TABLE telegram_schedule ADD COLUMN quiet_from VARCHAR(5);
ALTER TABLE telegram_schedule ADD COLUMN quiet_to VARCHAR(5);
ALTER TABLE telegram_schedule ADD CONSTRAINT ck_telegram_schedule_quiet
    CHECK ((quiet_from IS NULL AND quiet_to IS NULL) OR (quiet_from IS NOT NULL AND quiet_to IS NOT NULL AND quiet_from <> quiet_to));
ALTER TABLE telegram_delivery ADD COLUMN remind_at TIMESTAMP WITH TIME ZONE;
CREATE INDEX ix_telegram_delivery_remind ON telegram_delivery(remind_at);

-- Editing the buttons of a sent message.
ALTER TABLE telegram_outgoing ADD COLUMN method_new VARCHAR(32);
UPDATE telegram_outgoing SET method_new = method;
ALTER TABLE telegram_outgoing ALTER COLUMN method_new SET NOT NULL;
ALTER TABLE telegram_outgoing DROP COLUMN method;
ALTER TABLE telegram_outgoing RENAME COLUMN method_new TO method;
ALTER TABLE telegram_outgoing ADD CONSTRAINT ck_telegram_outgoing_method
    CHECK (method IN ('sendMessage','sendAudio','editMessageReplyMarkup'));

-- Lookups that scan the table today.
CREATE INDEX ix_telegram_outgoing_delivery ON telegram_outgoing(delivery_id);
CREATE INDEX ix_telegram_outgoing_owner ON telegram_outgoing(account_id, available_at);
```

## Mã cần đổi

**2 đến 10 câu**
- `TelegramTimes.next`: thay `Set.of(1,3,4,5)` bằng khoảng 1 đến 10, sửa câu báo lỗi.
- `TelegramDtos.ScheduleRequest`: `@Min(1) @Max(10)`.
- `TelegramCommand`: cho số 6 đến 10. Giới hạn 100 câu mỗi ngày trong `TelegramService` giữ nguyên.
- FE: thêm lựa chọn ở ô "Số câu mỗi lượt". 10 câu là 10 tin nhắn liền nhau, nên để mặc định 3.

**Nhiều giờ mỗi ngày**
- `TelegramSchedule`: đọc và ghi `local_time` dạng danh sách, giống cột `days`.
- `TelegramDtos.ScheduleRequest`/`ScheduleView`: thêm `times` (1 đến 6 giờ, không trùng). Giữ `time` là giờ đầu tiên để client cũ vẫn chạy.
- `TelegramTimes.next`: chọn giờ gần nhất trong mọi cặp ngày và giờ. Kiểm tra lại ngày đổi giờ DST.
- `UNIQUE(account_id, scheduled_at)` vẫn đúng, vì mỗi giờ là một thời điểm khác nhau.
- `TelegramFormat.schedule` và form FE: hiện và sửa danh sách giờ.

**Nhắc lại**
- Khi tạo đề theo lịch, đặt `remind_at = giờ gửi + reminder_minutes`. Đề lấy bằng `/hoc` và `/on` không nhắc.
- `TelegramWorker`: mỗi vòng lấy các đề có `remind_at <= now`. Trong transaction giữ guard rồi owner: bỏ qua nếu đề đã chấm, đã hủy hoặc lịch đang dừng; đặt `remind_at = NULL`; thêm một tin "còn N câu chưa trả lời" với nút gửi lại đề. Nhờ vậy mỗi đề nhắc đúng một lần, kể cả khi máy khởi động lại.

**Giờ yên lặng**
- Tính theo múi giờ của lịch, cho phép qua nửa đêm (22:00 đến 07:00).
- Áp dụng cho đề theo lịch và tin nhắc: dời `available_at` tới `quiet_to`. Tin trả lời lệnh, bấm nút và kết quả vẫn gửi ngay.
- Khi lưu lịch, báo lỗi nếu giờ gửi nằm trong giờ yên lặng.

**Đánh dấu lựa chọn trên nút**
- Cột `method` trong `TelegramOutgoing` đổi độ dài thành 32. `TelegramHttpGateway` thêm nhánh `editMessageReplyMarkup`, nội dung JSON gồm `message_id` và `reply_markup`.
- Không ghi `message_id` của tin sửa vào dòng hàng đợi, vì `UNIQUE(chat_id, message_id)` đã thuộc về tin gốc. Đặt `optional = true` để lỗi sửa nút không ảnh hưởng đề.
- `TelegramUpdateService`: sau khi ghi đáp án, thêm tin sửa nút với nhãn "✓ B". Khi đề đã chấm, gỡ nút.

## Trước khi áp dụng

- Sao lưu CSDL. Migration xóa và tạo lại hai cột, nên chạy khi BE đã dừng.
- JAR cũ vẫn đọc được bảng nếu chưa ai lưu 2 hoặc 6 đến 10 câu, hay nhiều giờ một ngày. Nếu đã lưu, JAR cũ sẽ lỗi khi tính giờ gửi. Muốn quay lại thì đưa các dòng đó về 1, 3, 4 hoặc 5 câu và một giờ trước.

## Đã thử

24/12/2026, trong bản sao tạm của mã nguồn (không phải repo này): khối SQL trên chạy sau V16 trên H2 ở chế độ PostgreSQL, rồi toàn bộ test Telegram hiện có đạt với schema mới (20 unit, 37 tích hợp).

**Chưa thử:** PostgreSQL thật, nâng cấp khi bảng đã có dữ liệu, và phần "Mã cần đổi" (chưa viết). Nên chạy thử trên bản sao CSDL trước.
