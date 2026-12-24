# TELEGRAM-UX-002: kết quả

24/12/2026. Thay đổi nằm trong working tree, chưa commit. Không migration, không thư viện mới, chưa gửi tin thật nào.

## Đã làm

- Nút A/B/C/D cho câu một đáp án. Bấm nút được ghi và chấm; bấm lại đề đã chấm chỉ hiện điểm cũ.
- Nhớ đáp án từng câu, đủ câu mới chấm một lần. Cú pháp `1=B` và các mã cũ vẫn nhận.
- Không cần Reply: tin thường tính cho đề chưa xong hiện gần nhất.
- Lệnh `/hoc`, `/on`, `/de`, `/thongke`, `/lich`, `/tamdung`, `/tieptuc`, `/help`.
- Tin nhắn không còn UUID, giờ ISO; giờ theo múi giờ của lịch.
- Thiếu câu thì gửi số câu đang có. Không có câu nào thì báo lý do một lần.
- `GET /api/telegram/statistics`, trang Telegram trên web có thống kê, danh sách lệnh và cách trả lời mới.
- Sửa thêm khi làm: các tin cùng thời điểm có thể tới sai thứ tự; lỗi không kết nối được giờ được thử lại; một mục ôn không có câu phù hợp không còn làm hỏng cả đề; câu đã gỡ không còn khiến webhook báo lỗi lặp lại.

## Sửa sau lượt đánh giá độc lập

| # | Đã đổi | Test chính |
|---|---|---|
| 1 | Một câu đã tới chat thì đề luôn trả lời được, không còn bị tạm dừng hay đổi lịch hủy. Câu không gửi được: nút **Gửi lại** / **Chấm câu đã làm**; trả lời hết câu đã nhận thì chấm luôn, câu thiếu không tính | `TelegramReliabilityIT.oneRejectedQuestion...`, `missingQuestions...`, `learnerWhoAnsweredBefore...`, `finishButton...`, `pauseAndScheduleChange...` |
| 2 | Tin không Reply chỉ tính trong 24 giờ. Lời chào, cảm ơn, biểu tượng, tên lệnh thiếu `/` không bị chấm, trừ khi có số câu hoặc là Reply (mở rộng ở N2) | `smallTalkAndForgotten...`, `replyAndNumberAlwaysCount...`, `TelegramFormatTest.chatWords...` |
| 3 | Nghe và Phát âm được báo là chỉ học trên web, cả trong bot và form lịch. Hết kiến thức mới thì dùng câu chưa làm của kiến thức đã gặp | `privateRecordings...`, `whenKnowledgeRunsOut...`, spec trang Telegram |
| 4 | Mất kết nối không tính vào 5 lần thử; thử lại 1 đến 5 phút một lần, bỏ sau 12 giờ; có mạng thì gửi ngay | `anOutageOfHours...`, `aReplyThatGetsThrough...`, `messagesOlderThanTwelveHours...` |
| 5 | Lịch ôn gửi lại đề ôn đang mở thay vì tạo bản thứ hai; `/on nghe` theo đúng bộ lọc; trả lời đúng chỉ dời lịch khi mục đã đến hạn | `scheduledReviewRepeats...`, `newDueItems...`, `onlyADueItem...` |
| 6 | Khi Reply, cả tin thuộc câu được Reply; chỉ dấu `=` chuyển sang câu khác | `TelegramAnswersTest.replyMeans...` |
| 7 | "Ôn lại được ngay: gõ /on"; hướng dẫn đáp án mở đầu bằng Reply, số trong ví dụ khác số câu | `TelegramFormatTest.hintsOfLongerLessons...`, `newMistakes...` |
| 8 | Tài liệu ghi schema V16; test chuỗi ngày qua hai lần đổi giờ | `streakCrossesBothClockChanges` |

15 trong 17 test đầu của `TelegramReliabilityIT` và test mục 6 trượt khi chạy trên mã trước khi sửa. Hai test còn lại giữ hành vi vốn đúng.

Khác đề nghị: `on`, `help`, `start` vẫn được chấm ở câu điền từ. "on" là giới từ hay gặp; từ chối nó khi sai sẽ lộ rằng đáp án sai.

## Sửa sau lượt đánh giá thứ hai

| # | Đã đổi | Test |
|---|---|---|
| N1 | Reply câu 2 với `2. make`, `2) make`, `2: make`, `2 make` được hiểu là `make`; câu trắc nghiệm nhận `2. A`, `2A`. Giữ nguyên số khi đáp án bắt đầu bằng số đó (`2 hours`) | `TelegramAnswersTest.replyMayRepeat...` |
| N2 | Tin không Reply bị từ chối theo cấu trúc và danh sách, không bao giờ xét đúng hay sai. 61 tin trò chuyện: còn 3 tin bị chấm (`on`, `help`, `start`), trước là 31. 25 đáp án thật: 24 được chấm đúng ngay, `hello` phải Reply | `chatIsNotGradedAndRealAnswersAre`, `refusingChatNeverDepends...` |
| N3 | Lịch ôn gửi lại câu còn mở của mọi đề ôn, rồi thêm đề mới cho đủ số câu, không lặp mục nào | `scheduledReviewFillsUp...` |
| N4 | Giữ nguyên, đã ghi vào tài liệu: sau khi mất mạng, câu trả lời lệnh mới có thể tới trước đề cũ. Chính tin mới đó báo rằng đã có mạng; giữ nó lại sẽ làm chậm tới 5 phút | |
| N5 | Câu dài bị tách tin chỉ tính là đã nhận khi mọi phần đã tới; thiếu phần cuối thì có nút **Gửi lại** | `longQuestionWithoutItsLastPart...` |

Khi sửa N3 còn thấy hai nhóm tin tạo cùng thời điểm có thể xen vào nhau; đã sửa trong `TelegramQueue.add`.

Sáu test mới hoặc mở rộng cho N1, N2, N3, N5 đều trượt khi chạy trên mã trước khi sửa.

## Quyết định

- Phản hồi khi bấm nút đi trong phần trả lời webhook (`answerCallbackQuery`), vì bảng hàng đợi chỉ cho `sendMessage` và `sendAudio`.
- Mỗi câu một tin, để nút và Reply gắn đúng câu.
- `/hoc` và `/on` chạy cả khi lịch tạm dừng. Cách nhau 10 giây, tối đa 100 câu tự lấy mỗi ngày.
- Mục đến hạn đang nằm trong đề ôn chưa trả lời thì gửi lại câu đó, dù đề đã cũ.
- Chuỗi ngày chỉ đếm đề Telegram đã chấm. Chưa có lịch thì dùng giờ Việt Nam.

## Kiểm tra

Maven chạy trong bản sao tạm của mã nguồn, JDK 17, H2:

| Lệnh | Kết quả |
|---|---|
| `mvn -q -B clean verify` | đạt, 282 test |
| `mvn -q -B -Preference -Dopenapi.export=<file> clean verify` | đạt, 286 test ở lượt trước; không chạy lại sau N1–N5 vì API không đổi. File xuất đã chép vào `docs/swagger.json` |
| FE: `ng test --watch=false --browsers=ChromeHeadless` | đạt, 134 test |
| FE: `ng build --output-path <thư mục tạm>` | đạt |

Trang Telegram đã xem ở 1280 px và 375 px bằng bản build và API giả.

## Chưa kiểm tra và giới hạn

- Chưa chạy với bot thật, chưa chạy trên PostgreSQL.
- Nút đã chọn không được đánh dấu trong khung chat; bot chỉ hiện thông báo ngắn. Cần đổi schema.
- Tin tiếng Anh vu vơ, tối đa 4 từ và ngoài danh sách, vẫn có thể bị chấm nếu có câu điền từ gửi trong 24 giờ.
- Lịch ôn có thể gửi câu của đề cũ kèm đề mới. Khi đó tin không Reply, kể cả `2=...`, tính cho đề hiện sau cùng; bot nhắc bấm nút hoặc Reply cho các câu của đề cũ.
- Mạng rớt sau khi đã nối tới Telegram thì không rõ tin đã đi chưa: bot không tự gửi lại, gõ `/de` để nhận lại.
- Quay về JAR cũ: đề đã chấm khi thiếu câu có trường `dropped` mà bản cũ chưa biết. Chưa thử quay lại.
- Audio riêng của web (`/api/learning/media/...`) vẫn không gửi được qua bot.
- Nhiều giờ mỗi ngày, nhắc lại, giờ yên lặng, 2 hoặc 6–10 câu cho lịch: [đề xuất schema](../../../docs/TELEGRAM-SCHEMA-PROPOSAL.md).

## Chủ dự án cần làm

1. Triển khai BE mới.
2. Chép lại helper trong [TELEGRAM-SETUP](../../../docs/TELEGRAM-SETUP.md) mục 3, chạy `telegram_admin setWebhook`, `telegram_admin getWebhookInfo` (phải thấy `callback_query`), `telegram_admin setMyCommands`.
3. Thử `/hoc`, bấm nút, `/thongke` bằng tài khoản thật.
