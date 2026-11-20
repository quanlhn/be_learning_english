# API luồng 02 — chọn khu học và luyện bài

Ngày xác minh: 2026-11-19. Dùng session LEARNER và CSRF từ [luồng 01](../ACCOUNT-001/API.md). Các API mới không public; GET không thay đổi lượt làm. Người học cần có cấp độ mặc định trước khi mở catalog/bắt đầu/nộp bài.

## Endpoints

| Method | Path | Kết quả |
|---|---|---|
| GET | `/api/learning/lessons?area=READING&level=C1&topic=transport&page=0&size=20` | Catalog phân trang, topics, selectedLevel, trạng thái từng bài |
| GET | `/api/learning/lessons/{lessonId}` | Tên, mục tiêu, ví dụ, số câu, trạng thái và latestAttemptId của chính người gọi |
| POST | `/api/learning/lessons/{lessonId}/attempts` | `{requestId: UUID}` -> 200 AttemptView; cùng ID trả cùng lượt, ID mới chủ động tạo lượt luyện mới |
| GET | `/api/learning/lessons/{lessonId}/continue` | Lượt gần nhất của bài, gồm câu chưa nộp và các kết quả đã lưu |
| GET | `/api/learning/continue` | Lượt chưa hoàn thành gần nhất để dùng nút Tiếp tục ở Hôm nay; 404 nếu không có |
| GET | `/api/learning/attempts/{attemptId}` | Tiến độ, câu hiện tại, lịch sử các câu đã nộp |
| GET | `/api/learning/attempts/{attemptId}/questions/{position}` | Câu hiện tại hoặc câu cũ đã nộp; không được mở vượt câu hiện tại |
| POST | `/api/learning/attempts/{attemptId}/questions/{position}/submissions` | `{requestId: UUID, answer: {...}}` -> 200 kết quả đã lưu, kể cả retry |
| GET | `/api/learning/attempts/{attemptId}/result` | Sau câu cuối: tổng câu, gradedQuestions, correctAnswers, mistakes, activities, answers |
| GET | `/api/review/items?page=0&size=20` | Inbox câu sai theo mục kiến thức của tài khoản; chưa có lượt ôn/chấm/lịch giãn cách luồng 03 |

`area`: VOCABULARY, GRAMMAR, PRONUNCIATION, READING, LISTENING. `level`: B1/B2/C1/C2. Khi bỏ level, dùng effectiveLevels[area] trong hồ sơ (override hoặc mặc định); truyền level chỉ đổi bộ lọc, không sửa hồ sơ. Topic dùng `[a-z0-9-]{1,80}`, page 0–100000, size 1–50. Không có bài -> items rỗng. Topics theo khu/cấp độ, độc lập với topic đang lọc. Lesson status NOT_STARTED/IN_PROGRESS/COMPLETED dựa trên lượt gần nhất.

UUID lesson/question version và ID số của attempt chỉ là mã tham chiếu, không cấp quyền; server luôn xác minh owner. Position API bắt đầu từ **1**; các cột order trong DB bắt đầu từ 0. Câu cũ có submission chứa đúng lựa chọn/kết quả đã lưu; câu chưa nộp chỉ có type/prompt, không chứa rules, đáp án đúng, explanation hay transcript.

## Payload theo dạng câu

Mỗi request nộp có UUID mới cho **một thao tác**; giữ nguyên UUID và payload khi mất mạng/gửi lại. Ví dụ:

```json
{"requestId":"c72e960f-5ee4-4af8-a091-694c6992ff76","answer":{"optionId":"b"}}
```

| type | Nội dung answer | Quy tắc |
|---|---|---|
| WORD_ASSEMBLY | `{"tileIds":["s","t","u","d","y"]}` | Mỗi ID ô chữ hiển thị dùng đúng một lần; server ghép text theo ID, không tin chuỗi tự khai |
| SENTENCE_ORDER | `{"tileIds":["train","left","before","arrived"]}` | Đủ thẻ, không lặp; thứ tự phải thuộc acceptedOrders đã duyệt |
| SINGLE_CHOICE | `{"optionId":"a"}` | Dùng cho nghĩa Anh–Việt/Việt–Anh, âm ship/sheep, âm tiết trọng âm, ghép tiêu đề, Reading/Listening chọn đáp án; cách hiển thị do prompt/options quyết định |
| TEXT_INPUT | `{"text":"make"}` | Điền từ/cụm, viết lại theo các đáp án duyệt; strip/collapse khoảng trắng, hoa thường/dấu kết câu theo rules của nội dung |
| ERROR_CORRECTION | `{"segmentId":"since","text":"for"}` | Đúng cả đoạn sai lẫn phần thay thế; trả segmentCorrect và answerCorrect riêng |
| READING_EVIDENCE | `{"optionId":"a","evidenceId":"s1"}` | Bắt buộc đủ hai phần; đúng cả hai mới đúng; trả answerCorrect/evidenceCorrect, chỉ ra câu căn cứ đúng |
| SELF_RECORDING | `{"activityStatus":"COMPLETED"}` hoặc SKIPPED | Không có điểm đúng/sai; mic bị từ chối có thể SKIPPED; không tính vào mẫu số chấm điểm |

Chỉ gửi field phù hợp với type. Option/tile/segment/evidence phải là ID có trong prompt. Text tối đa 2000 ký tự; ID tối đa 80, danh sách tile tối đa 50. Input chưa đủ/sai cấu trúc -> 400, không tạo đáp án hay đánh dấu sai. Không gửi grade/score từ client.

Prompt có instruction (tiếng Việt), text/context, options, tiles, sentences, errorSegments và audioUrl tùy dạng; mỗi phần chọn gồm `{id,text}`. ID ô riêng biệt kể cả khi hai chữ giống nhau. Backend không tự suy đoán đáp án hoặc dùng AI chấm tự do; nội dung phải có bộ đáp án/permutation duyệt.

## Tiến độ, retry và chấm điểm

AttemptView gồm id/lessonId/lessonTitle/area/level/startedAt, progress `{status,answeredQuestions,totalQuestions,currentPosition}`, currentQuestion và answers đã lưu. CurrentPosition=null khi hoàn thành. Chỉ câu hiện tại được nộp; GET câu tương lai bị từ chối. Continue không tạo lượt mới. ID start mới tạo lượt mới ngay cả khi đã có lượt đang làm; client nên dùng continue/latestAttemptId để tiếp tục thay vì vô tình restart.

SubmissionResult có requestId, attemptId, position, questionVersionId, answer, submittedAt, graded/correct, các cờ phần trả lời, feedback, reviewQueued và progress **tại thời điểm nộp**. Feedback sau nộp gồm đáp án/biến thể đúng, giải thích, ví dụ, evidence IDs và transcript Listening. Retry cùng payload trả nguyên snapshot này dù các câu sau đã hoàn thành; GET attempt để lấy tiến độ mới nhất.

Cùng requestId mà đổi payload/attempt/position -> 409; UUID mới cho câu đã nộp -> 409. Các thao tác được tuần tự theo owner, rồi attempt; unique constraints bảo vệ thêm. Đáp án, tiến độ và cập nhật inbox cùng transaction: lỗi ghi inbox rollback tất cả.

Final result chỉ mở sau khi đã ghi nhận mọi câu/hoạt động. Hai câu có chấm điểm và một bản thu, đúng một câu -> gradedQuestions=2, correctAnswers=1; activity liệt kê riêng, không chia cho 0 khi chỉ có activity. Mistakes chỉ gồm câu có chấm điểm bị sai. Một mục review cho mỗi tài khoản + knowledgeKey; nhiều lỗi tăng wrongCount nhưng không tăng số mục. Retry không tăng đếm và không đổi thời gian.

## Nội dung và media

Lượt làm chốt danh sách questionVersionId tại lúc bắt đầu. Phiên bản có rules riêng tư là bất biến qua API/ORM; tác giả phải tạo UUID/revision mới khi thay đổi nội dung, không sửa bản đã giao. Sửa danh sách câu hiện hành của bài không đổi căn cứ chấm của lượt cũ. Chỉ khởi động được bài published có 1–50 câu approved hợp lệ, cùng area/level.

Production chưa có giáo trình đã duyệt. [SQL local/test mẫu](../../../examples/learning-content.sql) nạp thủ công sau V3 vào database scratch; không auto-seed hay đưa vào JAR. [Hướng dẫn](../../../examples/README.md). Không có endpoint authoring/admin mới.

audioUrl lấy từ nội dung đã duyệt, chỉ relative path hoặc HTTPS; server không fetch URL. Tác giả cung cấp audio thật và media hosting phù hợp; fixture test dùng đường dẫn giả để kiểm tra hợp đồng, không phải audio sử dụng thực. Angular phát/tạm dừng/thử tải lại audio; tải lỗi không gọi submit và giữ draft. Browser tự ghi/phát lại, cho phép thu lại trước COMPLETED; không upload bản thu hoặc tự chấm phát âm. Transcript nằm ngoài prompt và chỉ mở sau nộp.

## Lỗi và bảo mật

ProblemDetail giữ các lỗi session/CSRF/validation của luồng 01. Learning code: LEVEL_REQUIRED, CONTENT_UNAVAILABLE, INVALID_ANSWER (kèm errors field), REQUEST_ID_REUSED, QUESTION_ALREADY_ANSWERED, QUESTION_NOT_CURRENT, ATTEMPT_NOT_FINISHED. Tài nguyên không tồn tại/không thuộc owner -> 404. Không trả rules/SQL/stack trace hoặc payload của tài khoản khác. Mọi POST vẫn cần token X-CSRF-TOKEN cùng cookie.

[Source](../../../src/main/java/com/learningenglish/learning/LearningController.java), [tests](../../../src/test/java/com/learningenglish/learning/LearningFlowIT.java), [RESULT](RESULT.md). PostgreSQL thực tế cần DB test riêng; kết quả H2 không thay thế kiểm chứng PostgreSQL.
