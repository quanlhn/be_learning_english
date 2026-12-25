# Luyện shadowing và lưu bản thu

Triển khai 01/12/2026. Khu Phát âm sử dụng bài SELF_RECORDING và giữ quy tắc FR-02.11: hoàn thành/bỏ qua, không tính vào số câu đúng/sai. Nội dung shadowing có phiên bản, audio mẫu và các đoạn có timestamp. Listening giữ nguyên quy tắc mở transcript sau khi nộp.

## Khu Nghe nói (25/12/2026)

Mục **Nghe nói** trên menu (`/speaking`) có hai phần:

- **Shadowing**: mọi bài SELF_RECORDING đang xuất bản, lọc theo cấp độ. Luyện từng câu, không cần mở lượt làm bài.
- **Bài nghe của tôi**: người học dán văn bản, trình duyệt đọc thành tiếng. Tối đa 50 bài, mỗi bài 3000 ký tự, 40 câu, 400 ký tự một câu; tạo tối đa 100 bài một ngày.

Cả hai có hai cách luyện: Nói theo và Nghe chép. Không cần key nào.

[V19](../src/main/resources/db/migration/V19__create_listening_and_speaking.sql) thêm bài nghe, tiến độ từng câu, lựa chọn đồng ý, và cho phép bản thu không gắn với lượt làm bài. **Chạy `pg_dump` trước khi lên V19.** Tiến độ gắn với từng câu mẫu: nhập lại bài với câu đã sửa thì câu mới bắt đầu lại từ đầu.

### Dữ liệu đi đâu

| Việc | Gửi tới | Hỏi trước |
|---|---|---|
| Nghe mẫu, thu, nghe lại, xem sóng âm, giọng đọc có trên máy | Không gửi đi đâu | Không cần |
| Lưu bản thu, lưu bài nghe | Máy chủ này | Người học bấm Lưu |
| Giọng đọc qua mạng | Nhà cung cấp trình duyệt nhận văn bản | Có, một lần |
| Kiểm tra từ | Nhà cung cấp trình duyệt có thể nhận giọng đọc | Có, một lần |
| Chấm phát âm | Microsoft Azure nhận bản thu và câu mẫu | Có, lưu ở máy chủ |

Đổi ý trong Bản thu của tôi. Rút đồng ý chấm phát âm thì các bản đang chờ chấm bị hủy. **Kiểm tra từ** dùng nhận dạng giọng nói của trình duyệt, chỉ nói máy nghe ra từ nào, không chấm điểm.

### Trần dung lượng

`SHADOWING_MAX_STORED_MB` (mặc định 60) cho mỗi người, `SHADOWING_TOTAL_STORED_MB` (mặc định 200) cho tất cả. Hết chỗ thì không lưu thêm được, bản thu vẫn nghe được trên máy người học.

## Lưu trữ đang dùng

Phiên bản này lưu **PCM WAV bằng PostgreSQL `bytea`** trong `shadowing_media.payload`, không dùng Base64 hay PostgreSQL large object/OID. Không cần tài khoản cloud để luyện, lưu, tải và xóa bản thu. Metadata, nội dung và kết quả nằm trong sáu bảng mới của [V11](../src/main/resources/db/migration/V11__create_shadowing.sql). Không sửa migration đã có.

- Mỗi bản thu 0,25–30 giây; upload tối đa 2 MiB, multipart request tối đa 3 MiB. WAV phải mono, PCM 16-bit, 16 kHz; server kiểm tra RIFF/chunks/thời lượng và loại bản thu im lặng. FE chuyển audio trình duyệt sang WAV trước khi upload.
- Mặc định tối đa 100 bản thu và 30 yêu cầu chấm/người/ngày UTC. Gửi lại cùng requestId và cùng dữ liệu không tạo bản thu mới; đổi payload với cùng ID trả 409.
- Audio được truy cập riêng bằng Bearer, không có đường dẫn public hoặc JWT trong URL. FE tải Blob bằng HttpClient rồi tạo URL tại thiết bị; response audio có `Cache-Control: no-store`.
- Mặc định giữ bản thu 7 ngày. API chặn ngay khi hết hạn; worker mỗi phút dọn tối đa 100 payload đã hết hạn. Kết quả đánh giá còn được giữ. Xóa chủ động xóa payload và kết quả đánh giá, hủy job; metadata phục vụ chống trùng request vẫn tồn tại.
- Audio mẫu không hết hạn và phải có nguồn/quyền sử dụng được ghi trong manifest. Nhập nội dung qua công cụ operator, không mở API upload mẫu cho learner.
- PostgreSQL xóa payload không đồng nghĩa backup/WAL cũ mất ngay. Cần đồng bộ chính sách giữ backup và quyền truy cập với chính sách dữ liệu người dùng.

PCM dùng khoảng 32 kB/giây: 15 giây ~480 kB. Ví dụ 100 người × 20 bản/ngày × 15 giây ~960 MB/ngày, ~6,72 GB cho 7 ngày, chưa tính WAL/backup/index. PostgreSQL phù hợp để bắt đầu; theo dõi dung lượng và backup trước khi mở rộng quota.

Khi chuyển cloud, [Azure Blob Storage](https://learn.microsoft.com/en-us/azure/storage/blobs/storage-blobs-overview), [Amazon S3](https://docs.aws.amazon.com/AmazonS3/latest/userguide/Welcome.html) hoặc [Cloudflare R2](https://developers.cloudflare.com/r2/) đều là hướng lưu object phù hợp. Điểm tích hợp hiện có là [RecordingStorage](../src/main/java/com/learningenglish/shadowing/RecordingStorage.java); bản này chỉ cung cấp adapter PostgreSQL. Adapter cloud tương lai cần object key/provider, private access, retry/xử lý object mồ côi và chuyển I/O ra ngoài transaction DB. Không đặt biến storage=cloud vì chưa có adapter cloud trong bản này.

Nguồn: [PostgreSQL bytea](https://www.postgresql.org/docs/current/datatype-binary.html).

## Bật chấm Azure tùy chọn

```text
SHADOWING_ASSESSMENT_ENABLED=true
AZURE_SPEECH_REGION=your-region
AZURE_SPEECH_KEY=<secret outside repository>
SHADOWING_PROSODY=false
SHADOWING_RETENTION_DAYS=7
```

Không bật assessment khi chưa có key/region hợp lệ. Mặc định tắt; bản thu vẫn lưu và nghe lại được. Không có điểm giả hoặc fallback tự nhận là chấm được. `SHADOWING_PROSODY=true` chỉ có tác dụng với bài `en-US` và có thể phát sinh phí bổ sung.

Gateway dùng JDK HttpClient và **Azure REST short-audio**, không cần thêm SDK/native library. Văn bản chuẩn/locale lấy từ phiên bản đoạn trên server, không nhận từ learner. Trả overall/accuracy/fluency/completeness/prosody nếu có, kèm lỗi từng từ/âm vị. Có hỗ trợ cả response dạng REST và nested PronunciationAssessment. Đây là điểm luyện phát âm, không phải đo độ giống giọng/audio mẫu, điểm CEFR hay chứng chỉ.

Job có lease 120 giây và token chống worker cũ ghi đè; tối đa 3 lần xử lý. Retry tự động có giới hạn cho 429/503, không tự retry timeout mơ hồ. Scheduler chấm riêng không chiếm scheduler match/Telegram; không có network call trong transaction. Crash sau khi provider đã xử lý nhưng trước khi lưu kết quả có thể dẫn đến một lần gọi lặp khi lease hết hạn; không cam kết exactly-once billing với dịch vụ ngoài. Không gọi/chấm lại một bản thu đã có job khi learner bấm nhiều lần.

Mặc định FE gửi WAV nên **không bắt buộc FFmpeg**. Muốn nhận thêm WebM/Opus, Ogg hoặc MP4/AAC qua API, cài FFmpeg trên server và đặt `SHADOWING_FFMPEG` là đường dẫn executable. Server chọn demuxer theo magic bytes, không nhận playlist; giới hạn thời gian/chờ/kích thước đầu ra. Nhánh này cần kiểm thử với bản FFmpeg của môi trường triển khai.

Giới hạn/quota và nhịp worker có thể cấu hình qua `app.shadowing.max-bytes`, `max-duration-seconds` (tối đa 30), `daily-uploads`, `daily-assessments`, `worker-delay-ms`, `cleanup-delay-ms`, `worker-enabled`. Khi đổi giới hạn upload phải đồng bộ `spring.servlet.multipart.*`.

Nguồn: [Azure short-audio REST, pronunciation, format và giới hạn](https://learn.microsoft.com/en-us/azure/ai-services/speech-service/rest-speech-to-text-short), [bảng giá](https://azure.microsoft.com/en-us/pricing/details/speech/).

## Nhập bài luyện đã duyệt

Chuẩn bị file WAV mono PCM 16 kHz và manifest theo [ví dụ](../examples/shadowing/manifest.example.json). Một bài có một hoạt động SELF_RECORDING và nhiều đoạn; mỗi đoạn không quá 20 giây để vẫn thu đủ ở tốc độ 0,75×, audio tổng không quá 300 giây/10 MiB. Các đoạn theo thứ tự, không chồng nhau. Manifest và audio phải cùng thư mục hoặc thư mục con; không nhận đường dẫn thoát ra ngoài.

Sau khi build standard JAR, chạy từ checkout bằng Java 17+, không đưa password/key vào dòng lệnh. DB_* lấy từ môi trường riêng. App phải được migrate tới schema mới nhất trước (V13 sau khi thêm chức năng admin; bao gồm V11 shadowing); importer không chạy migration, HTTP, auth hoặc worker. Có thể nhập bài qua [giao diện admin](ADMIN-AUTHORING.md) thay cho CLI.

```powershell
# Chỉ kiểm tra file và in hash, không cần database.
java -Dloader.main=com.learningenglish.shadowing.ShadowingImportCommand -cp target/be-learning-english-0.0.1-SNAPSHOT.jar org.springframework.boot.loader.launch.PropertiesLauncher examples/shadowing/manifest.example.json --check

# Sau khi nghe audio, kiểm tra transcript/timestamp/quyền sử dụng và duyệt đúng hash:
java -Dloader.main=com.learningenglish.shadowing.ShadowingImportCommand -cp target/be-learning-english-0.0.1-SNAPSHOT.jar org.springframework.boot.loader.launch.PropertiesLauncher path/to/manifest.json --publish-reviewed SHA256_FROM_CHECK
```

Ví dụ manifest không kèm audio học giả. Thay `audioFile`, timestamps và nguồn thực tế trước khi chạy. Import cùng lessonId/hash là replay; nội dung thay đổi phải dùng lessonId mới để giữ nguyên phiên bản của lượt học cũ. Các thay đổi được ghi trong một transaction. Mọi thao tác production/import là bước operator riêng, chưa được chạy trong task triển khai.

## Luồng người học và API

Mở Nghe nói → chọn bài → Nghe mẫu → Thu âm → so sóng âm, nghe lại. Bài shadowing trong Học → Phát âm dùng cùng màn hình này. Bản thu nằm trên máy người học cho tới khi bấm Lưu bản thu. Đổi câu không mất bản thu; rời trang mới hỏi. Trong bài học, thu ít nhất một câu thì hoàn thành được, không cần lưu; từ chối micro thì bỏ qua được. Phím tắt: Space nghe mẫu, R thu hoặc dừng, phím mũi tên đổi câu.

`/profile/recordings` hiển thị lịch sử, nghe/xóa và kết quả chấm; có phân trang. Chấm tự động chỉ chạy khi người học yêu cầu. Tại bài học, điểm hiện riêng, không đưa tự động vào review_item hoặc leaderboard.

| API | Mục đích |
|---|---|
| GET /api/shadowing/attempts/{attemptId}/questions/{position} | Bài/đoạn theo phiên bản câu và quyền sở hữu lượt học |
| GET /api/shadowing/exercises/{id}/audio | Audio mẫu đã duyệt, cần Bearer |
| GET /api/shadowing/library, /library/{lessonId} | Bài shadowing đang xuất bản, các câu, tiến độ |
| POST /api/shadowing/takes | Multipart: requestId, mode, playbackRate, audio và một trong ba: attemptId + position + segmentId, segmentId, sentenceId; 201 |
| /api/listening/sets, /sets/{id} | Tạo, xem, xóa bài nghe tự tạo |
| PUT /api/listening/practice | Ghi đã luyện một câu, kèm kết quả nghe chép nếu có; 204 |
| GET /api/speech/capabilities | Có chấm được không, vùng, giới hạn, đã đồng ý chưa |
| PUT, DELETE /api/speech/consents/ASSESSMENT | Đồng ý hoặc rút đồng ý chấm phát âm |
| GET /api/shadowing/takes?attemptId=&page=0&size=20 | Lịch sử riêng, mới nhất trước |
| GET /api/shadowing/takes/{id} | Metadata, trạng thái còn audio và job hiện tại |
| GET /api/shadowing/takes/{id}/audio | WAV riêng; hết hạn/xóa trả 410 |
| DELETE /api/shadowing/takes/{id} | Xóa audio/kết quả, hủy job; 204 |
| POST /api/shadowing/takes/{id}/assessments | Tạo/đọc lại job duy nhất; 202 |
| GET /api/shadowing/assessments/{id} | Trạng thái/kết quả riêng |

Nguồn hợp đồng đầy đủ: [swagger.json](swagger.json). Test tự động dùng H2 PostgreSQL mode và gateway mock; chỉ xác nhận chất lượng chấm sau khi chạy pilot với audio tiếng Anh thật của người học và tài khoản Azure thật.
