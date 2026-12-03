# Tài khoản admin và biên soạn nội dung

Cập nhật 01/12/2026. Triển khai trong BE Spring Boot hiện tại và FE Angular hiện tại, không thêm dependency. Migration mới **V12** lưu role tài khoản; **V13** lưu nháp/duyệt/bài học quản trị và cờ hiển thị cho learner. Các migration trước giữ nguyên. Không có tài khoản, mật khẩu hoặc khóa bootstrap mặc định.

## Tạo admin đầu tiên

Vì các API `/api/admin/**` đều cần ADMIN, cần bootstrap admin đầu tiên bằng API riêng. Operator đặt **ADMIN_BOOTSTRAP_SECRET** là chuỗi ngẫu nhiên ít nhất 32 ký tự trong môi trường server riêng rồi khởi động bản mới. Không đưa khóa vào FE, source, URL, log hay Git.

Gọi `POST /api/auth/admin/bootstrap` bằng HTTPS, header `X-Admin-Bootstrap-Secret: <khóa server>` và JSON:

```json
{"email":"admin@example.com","password":"REPLACE_WITH_YOUR_OWN_STRONG_PASSWORD"}
```

API trả 201 cùng profile/roles, không trả JWT hay mật khẩu. Khóa sai hoặc chưa cấu hình trả 403. Khi đã tồn tại một ADMIN, API trả 409; một guard row trong DB khóa các request đồng thời nên chỉ tạo được một admin đầu tiên. Dùng email chưa đăng ký; API không tự nâng quyền một learner đã có.

Sau khi tạo thành công, xóa ADMIN_BOOTSTRAP_SECRET khỏi môi trường server và restart. Đăng nhập admin qua `/api/auth/login` hoặc giao diện login hiện có. FE chuyển admin đến `/admin/questions` mà không bắt chọn cấp độ học trước.

Bootstrap chỉ phục vụ operator, không có form chứa khóa bootstrap trong website. Task triển khai chưa gọi API này trên database thật và không tự sinh admin.

## Tạo thêm admin

Admin đăng nhập rồi gọi `POST /api/admin/accounts` bằng `Authorization: Bearer <accessToken>` với cùng JSON email/password, hoặc mở **Quản trị → Tài khoản admin**. Learner nhận 403, chưa đăng nhập nhận 401. Tài khoản mới có cả `LEARNER` và `ADMIN`, đăng nhập riêng bằng mật khẩu đã đặt; người tạo vẫn giữ phiên của mình.

Đăng ký public chỉ tạo LEARNER, kể cả payload cố thêm `roles`. Role được lưu trong `account_role`; profile/login trả roles và JWT ghi snapshot roles. Quyền cho mỗi request được lấy lại từ database sau khi kiểm tra chữ ký/hash/expiry/revocation của token, không lấy quyền admin từ decode JWT trên FE. Token learner cũ tiếp tục hợp lệ; các tài khoản trước V12 được seed LEARNER. Nếu operator xóa ADMIN trong DB, token cũ không tiếp tục có quyền quản trị. Chưa thêm API nâng/hạ quyền hoặc xóa tài khoản.

## Kịch bản biên soạn nhanh

1. Mở **Câu hỏi & duyệt bài → Tạo câu hỏi**.
2. Chọn kỹ năng, mẫu và cấp độ. Form tự đổi theo mẫu; không nhập JSON/quy tắc chấm thô.
3. Tìm từ bằng tiếng Anh hoặc nghĩa tiếng Việt. Bấm **Dùng từ này** để điền từ/nghĩa/IPA; mẫu từ vựng có gợi ý phương án nhiễu từ các từ khác cùng loại từ. Dữ liệu từ kho có thể chưa được duyệt, nên admin vẫn kiểm tra nghĩa và phương án.
4. Điền ngữ cảnh, đáp án, giải thích và audio nếu mẫu cần. **Lưu nháp** cho phép nội dung chưa hoàn chỉnh; **Xem trước & làm thử** và **Lưu & gửi duyệt** kiểm tra đầy đủ.
5. Mở câu trong trạng thái **Chờ duyệt**, làm thử và đọc đáp án/giải thích, bấm **Duyệt câu hỏi** hoặc **Trả lại chỉnh sửa** với lý do. Cùng admin có thể tạo và duyệt; không bắt buộc hai tài khoản khác nhau.
6. Mở **Ghép & xuất bản bài học**. Chọn câu đã duyệt cùng kỹ năng/cấp độ, chỉnh thứ tự, đặt tên/mục tiêu/chủ đề rồi **Lưu & xuất bản**. Mã chủ đề được tạo tự động từ tên trên FE.

| Kỹ năng | Mẫu có sẵn |
|---|---|
| Từ vựng | Anh–Việt, Việt–Anh, ghép chữ, điền từ theo ngữ cảnh |
| Ngữ pháp | Trắc nghiệm, điền/viết lại, xếp từ, tìm/sửa phần sai |
| Phát âm | Phân biệt âm/trọng âm bằng audio, shadowing chia đoạn |
| Reading | Trắc nghiệm, chọn bằng chứng, trả lời ngắn |
| Listening | Trắc nghiệm, nghe/điền từ; audio và transcript bắt buộc |

Gợi ý từ/đáp án là dữ liệu có sẵn, không phải AI sinh câu hoặc xác minh ngữ pháp. Với bài đọc/nghe/ngữ pháp, admin cung cấp văn bản/audio/ngữ cảnh và đáp án được chấp nhận. Các thẻ xếp câu được tạo từ câu đúng; có thể thêm cách xếp khác bằng câu văn, hệ thống kiểm tra dùng đủ các thẻ. Các phương án trắc nghiệm được xáo khi xuất bản, giữ nguyên ID và đáp án đúng.

## Nháp, duyệt và phiên bản

### Duyệt hàng loạt bằng một lệnh

Operator có thể dùng `scripts/approve_draft_questions.py` (Python 3, không cài thư viện). Trên Ubuntu đã copy script vào home:

```bash
python3 ~/approve_draft_questions.py --email admin@quanlhn.com
```

Script hỏi mật khẩu admin trực tiếp, đăng nhập BE mặc định `http://127.0.0.1:8080`, chụp đủ các trang DRAFT trước khi thay đổi trạng thái, rồi gọi API submit → approve với version hiện tại cho từng câu. Phạm vi là **mọi bản nháp quản trị, mọi cấp độ/kỹ năng**, không giới hạn bộ 800. Không sửa SQL trực tiếp, không tự xuất bản lesson. Token chỉ giữ trong RAM và thu hồi khi kết thúc; không dùng token dán vào command/history.

Thêm `--check` để chỉ đếm, hoặc `--include-pending` để duyệt cả PENDING_REVIEW còn lại sau một lần chạy gián đoạn. Mỗi câu có transaction riêng: nếu lỗi/409, script dừng, các câu đã duyệt vẫn được giữ; xử lý lỗi rồi chạy lại. Chỉ dùng HTTP trên loopback; server từ xa cần `--base-url https://learning.quanlhn.com`. Công cụ duyệt các bản nháp quản trị V13, không chuyển các draft cũ trong pipeline CLI từ vựng thành bản nháp quản trị.

Luồng: `DRAFT → PENDING_REVIEW → APPROVED` hoặc `REJECTED → DRAFT → PENDING_REVIEW`. Nháp chưa hoàn chỉnh chỉ admin đọc; submit/approve luôn kiểm tra template/kỹ năng, options/đáp án, codec, audio, transcript và đoạn shadowing trên BE. Client không thể bỏ qua kiểm tra bằng cách tự gọi API.

Mỗi lần ghi/duyệt dùng `version`. Admin khác sửa trước thì request cũ trả 409 `DRAFT_CHANGED`; không ghi đè. Gửi lại submit/approve cùng version đã áp dụng có thể trả kết quả hiện tại, không tạo thêm phiên bản học. Audit ghi ai tạo/sửa/gửi/duyệt/từ chối, thời điểm, version và nhận xét.

Câu đã duyệt không được sửa trực tiếp. **Nhân bản** tạo câu độc lập; **Tạo phiên bản chỉnh sửa** mở nháp cùng question_key, khi duyệt sẽ append revision mới. Mỗi family chỉ có một nháp revision đang mở để tránh hai bản sửa cạnh tranh; duyệt cùng family được serialize. Bản cũ và JSON câu hỏi cũ không đổi.

**Duyệt câu hỏi chưa đồng nghĩa xuất bản cho learner.** Câu admin mới có `learner_visible=false` tới khi nằm trong bài đã xuất bản. Match/review/Telegram không chọn câu admin mới chưa xuất bản. Bài đã xuất bản không sửa bằng API quản trị; có thể tạo bài mới từ các câu đã duyệt. Lượt học/result cũ tiếp tục dùng question version đã pin.

Các câu hỏi/lesson tạo bằng CLI từ vựng hoặc importer trước đây không tự chuyển thành nháp quản trị trong task này. Chúng giữ nguyên dữ liệu/quy trình xuất bản cũ. Giao diện quản trị quản lý các nháp tạo qua API quản trị; không tự duyệt hàng loạt nội dung cũ.

## Audio

Audio mẫu được lưu trong kho `shadowing_media` PostgreSQL bytea hiện có, metadata/nguồn ở `authoring_media`. FE nhận file audio, chuẩn hóa PCM WAV 16 kHz mono trên thiết bị; BE kiểm tra file thực tế. Giới hạn mẫu 300 giây/10 MiB. Nêu rõ người đọc/nguồn và quyền sử dụng, nghe lại trước khi duyệt. Audio mẫu không áp dụng retention bảy ngày của bản thu learner.

Audio chưa xuất bản chỉ đọc qua `/api/admin/media/{id}/audio`. `/api/learning/media/{id}` chỉ phục vụ asset đã được dùng trong bài xuất bản. FE tải Blob bằng Bearer và thu hồi URL khi rời trang; không đặt JWT trong URL. Shadowing xuất bản dùng endpoint audio theo exercise version và metadata chia đoạn. Listening vẫn không trả transcript/đáp án trước khi nộp.

Giới hạn multipart toàn app tăng lên 10 MiB/file, 12 MiB/request để nhận mẫu audio. Upload bản thu learner vẫn bị kiểm tra giới hạn riêng 2 MiB/30 giây bởi ShadowingService/AudioNormalizer.

Telegram hiện chỉ gửi được audio dạng HTTPS mp3/m4a theo gateway có sẵn. Câu dùng audio riêng `/api/learning/media/` không được chọn để gửi đề Telegram; review trên Telegram có thể ghi CONTENT_UNAVAILABLE. Học/ôn/match trên web tải audio này bằng Bearer bình thường. Không mở audio riêng thành URL public chỉ để phục vụ bot.

## API

| Nhóm | API |
|---|---|
| Tài khoản | POST /api/auth/admin/bootstrap; POST /api/admin/accounts |
| Mẫu/từ điển | GET /api/admin/question-templates; GET /api/admin/vocabulary?q=...; GET /api/admin/vocabulary/{id}/alternatives |
| Nháp câu hỏi | GET/POST /api/admin/questions; GET/PUT /api/admin/questions/{id} |
| Duyệt | POST /api/admin/questions/{id}/submit, /approve, /reject; GET /events |
| Nhân bản/revision | POST /api/admin/questions/{id}/copy với {"revision":false hoặc true} |
| Làm thử | POST /api/admin/questions/preview với content và answer tùy chọn |
| Audio | POST /api/admin/media multipart; GET /api/admin/media/{id}; GET /api/admin/media/{id}/audio |
| Bài học | GET/POST /api/admin/lessons; GET/PUT /api/admin/lessons/{id}; POST /api/admin/lessons/{id}/publish |

Hợp đồng/DTO đầy đủ: [swagger.json](swagger.json). BE bảo vệ mọi `/api/admin/**` bằng ADMIN kể cả endpoint lookup/preview/media; FE AdminGuard và menu chỉ hỗ trợ trải nghiệm, không thay thế phân quyền server.

## Triển khai và kiểm tra

Sao lưu DB theo quy trình vận hành, deploy bản standard và áp dụng V12/V13 qua Flyway. Task chỉ chạy migration trong database test, không chạm DB thật. Tạo admin đầu tiên bằng API bootstrap với khóa ngẫu nhiên riêng, gỡ khóa sau khi dùng, đăng nhập FE và thử tạo → làm thử → gửi duyệt → duyệt → ghép bài → xuất bản → học bằng tài khoản learner. Kiểm thử tự động dùng H2 PostgreSQL mode; cần chạy smoke test PostgreSQL và browser/audio thật khi triển khai.
