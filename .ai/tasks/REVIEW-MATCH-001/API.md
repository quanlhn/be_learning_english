# API luồng 03 và 04

Cập nhật 2026-11-19. Dùng session LEARNER và CSRF của [luồng 01](../ACCOUNT-001/API.md). Không có route public mới; POST/PUT vẫn gửi cookie và X-CSRF-TOKEN. Sau xác thực/đăng xuất lấy token mới qua GET `/api/auth/csrf`. Các mã câu hỏi/câu trả lời dùng lại hợp đồng [luồng 02](../LEARNING-001/API.md).

## Luồng 03: danh sách, lịch sử và lượt ôn

| Method | Path | Hành vi |
|---|---|---|
| GET | `/api/review/items?page=0&size=20` | Giữ fields cũ, bổ sung due/correctStreak; source phản ánh nguồn lỗi gần nhất |
| GET | `/api/review/summary` | totalItems, dueItems, nextDueAt, state, serverTime; state NO_HISTORY / NOT_DUE / DUE |
| GET | `/api/review/items/{itemId}/history` | Lịch sử của chính owner, nguồn/phiên bản/thời gian/outcome/hint/answer/feedback/nextDueAt |
| POST | `/api/review/sessions` | Tạo/chốt lượt từ mục đến hạn, filter area/level tùy chọn; UUID retry trả cùng lượt |
| GET | `/api/review/sessions/continue` | Lượt ôn chưa hoàn thành gần nhất; 404 nếu không có |
| GET | `/api/review/sessions/{id}` | Tiến độ, câu hiện tại và các response đã lưu |
| POST | `/api/review/sessions/{id}/questions/{position}/hint` | Xin gợi ý đã duyệt, đánh dấu hintUsed trên server; không hẹn lịch đến khi nộp |
| POST | `/api/review/sessions/{id}/questions/{position}/responses` | Nộp câu hiện tại, lưu lịch mới/kết quả/hint/history atomically |
| GET | `/api/review/sessions/{id}/result` | Sau câu cuối: tổng mục, đúng độc lập, đúng có gợi ý, sai và các response/liên kết bài gốc |

History: page 0–100000, size 1–50; sắp occurredAt rồi ID tăng dần. Inbox giữ dueAt/ID tăng dần. Source: WEB_LESSON, QUICK_MATCH, REVIEW, TELEGRAM. lessonId/lastSubmissionId có thể null với nguồn không phải bài web; client chỉ hiển thị link bài gốc khi có. Các response cũ vẫn tồn tại; V5 backfill lịch sử web cũ từ JSON đã lưu.

Start body:

```json
{"requestId":"11111111-1111-4111-8111-111111111111","limit":20,"area":"VOCABULARY","level":"B2"}
```

limit mặc định 20, tối đa 50; area/level có thể bỏ. Chọn mục `dueAt <= serverTime`, mỗi mục một lần, theo hạn sớm nhất. Ưu tiên một phiên bản khác đã duyệt cùng knowledge/area/level; nếu không có dùng bản gốc. Chốt ID phiên bản khi tạo lượt. Không có mục phù hợp -> 409 NO_DUE_ITEMS; gọi summary để hiển thị trạng thái trống hoặc thời điểm gần nhất và lối về Học. Cấp độ mặc định chưa thiết lập -> LEVEL_REQUIRED.

Question chứa position (1-based), reviewItemId, questionVersionId, lessonId, type/prompt và hintAvailable/hintUsed. Hint text chỉ xuất hiện khi đã xin. Không trả rules/đáp án/transcript trước khi nộp. Server ghi nhận việc xin gợi ý; client không được dùng field tự khai để nhận kết quả độc lập.

Submit body giống luồng 02:

```json
{"requestId":"22222222-2222-4222-8222-222222222222","answer":{"text":"made"}}
```

Result có answer, submittedAt, correct, hintUsed, outcome, feedback, nextDueAt và progress lúc nộp. Outcome INDEPENDENT_CORRECT / ASSISTED_CORRECT / WRONG. Cùng UUID và payload trả nguyên kết quả/lịch cũ kể cả khi đã trả câu sau; đổi payload dưới UUID cũ -> REQUEST_ID_REUSED; câu đã nộp không được ghi lần nữa. GET session để xem tiến độ hiện tại. Lượt đã chốt vẫn chấm theo bản đã giao dù lịch mục thay đổi sau đó.

Mặc định lịch (SRS chưa ấn định thuật toán): sai +15 phút; đúng có gợi ý +6 giờ; đúng độc lập +1 ngày, gấp đôi theo chuỗi và tối đa 30 ngày. Sai/có gợi ý reset chuỗi; lỗi mới từ nguồn học/trận đưa mục về đến hạn và reset chuỗi. Thời điểm hẹn tính từ lần nộp được lưu, không từ lần retry. Có thể cấu hình Spring properties:

```yaml
app:
  review:
    wrong-delay: 15m
    assisted-delay: 6h
    initial-correct-delay: 1d
    max-correct-delay: 30d
```

Yêu cầu delay dương và wrong < assisted < initialCorrect <= maxCorrect <= 365 ngày; cấu hình sai làm startup thất bại. Tài khoản chưa có lỗi thấy NO_HISTORY; tất cả chưa đến hạn thấy NOT_DUE + nextDueAt. Sau mỗi response summary tính lại từ DB.

TELEGRAM hiện là **hợp đồng ingestion nội bộ đáng tin cậy** qua MistakeSource/ReviewInboxService và dùng cùng bảng lịch. Không có webhook/link/send scheduler public của bot trong task này. Duplicate source event không tăng count/history hai lần; bot thật thuộc luồng 05.

## Luồng 04: phòng đấu

| Method | Path (prefix `/api/matches/rooms`) | Hành vi |
|---|---|---|
| POST | `/` | Tạo phòng + host; UUID retry không tạo phòng mới |
| POST | `/join` | code + displayName; người cũ reconnect giữ nguyên player/answer kể cả phòng đã bắt đầu/đầy |
| GET | `/{id}` | Trạng thái chung/current question/deadline/serverTime + receipt của chính mình |
| PUT | `/{id}/configuration` | Host, chỉ WAITING; thay cấu hình khác sẽ reset ready của mọi người |
| PUT | `/{id}/ready` | `{ready:true/false}` của chính mình trong WAITING |
| POST | `/{id}/start` | Host, >=2 người và tất cả ready; chốt bộ đề/timeline. Retry không reset giờ |
| POST | `/{id}/questions/{position}/answers` | Nộp một answer hợp lệ trước deadline, UUID retry trả receipt cũ |
| GET | `/{id}/leaderboard` | Chỉ thành viên, sau FINISHED; bảng chung giống nhau cho mọi người |
| GET | `/{id}/me/mistakes` | Chỉ lỗi/bỏ qua của chính người gọi; không có API đọc đáp án của player khác |

Create body:

```json
{
  "requestId":"33333333-3333-4333-8333-333333333333",
  "displayName":"Mai",
  "config":{"area":"GRAMMAR","level":"B2","questionCount":5,"secondsPerQuestion":20,"maxPlayers":4}
}
```

Tên do người dùng tự nhập, trim, 1–60 ký tự; không tự công khai email. 1–20 câu, 5–120 giây/câu, 2–8 người. Mã mời 16 ký tự hex, không phân biệt hoa thường ở join. Join body `{code,displayName}`. Cùng tài khoản reconnect không đổi tên/ready hoặc thêm player. Mã không có -> 404, hết chỗ -> ROOM_FULL, người mới vào trận đã bắt đầu -> ROOM_STARTED. Cấu hình không đủ câu hợp lệ -> INSUFFICIENT_CONTENT; không đưa SELF_RECORDING vào trận chấm điểm.

Room gồm id/code/status/config/players/selfPlayerId/host/serverTime/questionOpenedAt/deadline/currentQuestion/ownSubmission. Player ID là mã theo phòng, không phải account UUID. Không trả điểm/keys/feedback trong khi trận chạy. Receipt chỉ có requestId/roomId/position/acceptedAt/submitted; không có đúng/sai. Giao diện chia sẻ link bằng code từ frontend.

### Đồng hồ và retry

REST polling: client GET room khoảng mỗi giây, hiển thị đồng hồ theo serverTime/deadline. Không có dependency WebSocket mới. Câu 1 mở lúc start, câu tiếp mở theo slot cố định; server không chuyển sớm khi mọi người đã nộp. Tại đúng deadline câu cũ đã hết hạn; gửi sau hạn bị từ chối và không thêm điểm. Điểm/thời gian do server tính; không dùng timestamp/score từ client. Người cũ reconnect ở câu hiện tại, câu quá hạn chưa trả được tính bỏ qua.

POST answer dùng requestId + answer như luồng 02. Cùng UUID/payload trả receipt nguyên gốc kể cả sau hạn/kết thúc; UUID mới cho câu đã trả hoặc UUID cũ đổi answer -> 409. POST start lần nữa không chốt lại đề hoặc đổi deadline.

Kết thúc sau hạn câu cuối. Job quét mặc định mỗi 1000ms, mỗi batch tối đa 100 phòng, tự hoàn tất cả khi không ai còn kết nối; GET room/result cũng reconcile nếu đã đến hạn. Cấu hình `app.matches.tick-delay` (milliseconds) và `app.matches.scheduling-enabled` (mặc định true). Tắt job chỉ cho test/hoạt động có chủ đích; khi tắt và không có request, phòng không tự finalize. Hạn nộp vẫn được kiểm tra ở mọi submit.

### Kết quả và riêng tư

Đúng một câu =1; sai/bỏ qua=0. Xếp score giảm dần, sau đó tổng milliseconds dùng cho **các câu đúng** tăng dần. Hai chỉ số bằng nhau đồng hạng theo competition rank (1,1,3). Board rows chỉ có rank/displayName/score/correctAnswers/correctTimeMillis; không có accountId/email/answer/feedback. Chủ phòng cũng không được xem đáp án riêng của người khác.

MyResult gồm rank/score/time và mistakes của chính mình. Mỗi lỗi có position/version/type/prompt/status/answer/feedback; status WRONG hoặc SKIPPED, answer=null khi bỏ qua. Sau chốt trận chỉ câu **đã trả sai** vào review; câu bỏ qua vẫn ở MyResult nhưng không tạo mục ôn. Lịch sử WEB_LESSON/QUICK_MATCH cùng knowledgeKey gộp một mục, giữ đủ nguồn. Finalize lặp không tăng count/history; nếu ghi inbox lỗi, toàn bộ finalization rollback và job/request sau thử lại.

### Mã lỗi

Ngoài lỗi session/CSRF/validation sẵn có: HOST_REQUIRED (403), PLAYERS_NOT_READY, ROOM_FULL, ROOM_STARTED, ROOM_CAPACITY, MATCH_NOT_RUNNING, MATCH_NOT_FINISHED, ANSWER_DEADLINE_PASSED, QUESTION_NOT_CURRENT, QUESTION_ALREADY_ANSWERED, REQUEST_ID_REUSED, INSUFFICIENT_CONTENT. Người ngoài phòng/tài nguyên không có ->404. Kết quả trả JSON ProblemDetail, không SQL/private payload.

[Source review](../../../src/main/java/com/learningenglish/review/ReviewController.java), [source match](../../../src/main/java/com/learningenglish/match/MatchController.java), [RESULT](RESULT.md). V4 mở rộng review/session/history, V5 Java backfill dữ liệu web cũ, V6 tạo phòng đấu. V1–V3 không đổi; không chạy migration production trong task này.
