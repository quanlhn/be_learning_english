# Tạo câu hỏi và lesson từ kho từ vựng

Ngày 30/11/2026 — `VOCABULARY-GENERATION-001`. Đã triển khai **hàm service và CLI gọi riêng**: xem chủ đề → preview → tạo nháp → xem lại → xuất bản. Dữ liệu đọc từ các bảng `vocabulary_*` đã nhập; không cần dịch vụ AI/API key hoặc tải lại CSV.

## Các thành phần

| Thành phần | Vai trò |
|---|---|
| [VocabularyLessonGenerator](../src/main/java/com/learningenglish/vocabulary/VocabularyLessonGenerator.java) | Tạo nội dung theo mẫu, chọn distractor, phân nhóm topic/level và chia lesson. |
| [VocabularyLessonGenerationService](../src/main/java/com/learningenglish/vocabulary/VocabularyLessonGenerationService.java) | Hàm dùng lại trong Spring: `topics`, `preview`, `generate`, `show`, `publish`; transaction, snapshot, replay và phiên bản. |
| [LearningContentAuthoringService](../src/main/java/com/learningenglish/learning/LearningContentAuthoringService.java) | Ranh giới module learning: kiểm tra codec/grader và ghi câu hỏi/lesson trong transaction do service generation quản lý. |
| [VocabularyLessonGenerationCommand](../src/main/java/com/learningenglish/vocabulary/VocabularyLessonGenerationCommand.java) | Entry point Java độc lập, không khởi động HTTP/JWT/worker. |
| [Generate-VocabularyLessons.ps1](../scripts/Generate-VocabularyLessons.ps1) | Gọi thuận tiện trên Windows, dùng cấu hình `.env` hiện có. |
| [V10](../src/main/resources/db/migration/V10__create_vocabulary_generation.sql) | Lưu generation run, lesson sinh ra và provenance từ context nguồn tới phiên bản câu hỏi. |

Mặc định sinh `SINGLE_CHOICE` Anh → nghĩa Việt, bốn lựa chọn và một đáp án. Prompt dùng từ/cụm từ, chủ đề và từ loại nguồn; chưa có ngữ cảnh ví dụ vì CSV không cung cấp. Không tạo audio hoặc câu ví dụ giả.

## Quy tắc chọn từ và câu hỏi

- Chọn theo **một cấp độ**, tùy chọn một `topicId`. Cùng đầu vào sẽ cho cùng nội dung preview/hash; không phụ thuộc thứ tự DB trả dữ liệu.
- Ba distractor phải cùng chủ đề, cấp độ, từ loại với từ mục tiêu, khác mục từ và khác nghĩa hiển thị. Loại nghĩa trùng/bao chứa/đồng nghĩa được liệt kê rõ bằng dấu phẩy hoặc chấm phẩy; loại các nghĩa đã biết khác của cùng mục từ khỏi distractor.
- Chưa thể nhận diện mọi cặp đồng nghĩa bằng quy tắc chuỗi. Nội dung vẫn cần người duyệt ngữ nghĩa, chất lượng distractor, CEFR và quyền dùng nguồn trước khi xuất bản.
- Bỏ qua headword có ngoặc/slash/chú thích hoặc ký hiệu chưa được xử lý; nguồn gộp nhiều POS/nghĩa, ghi chú `REQUIRE_REVIEW`, nghĩa quá dài hoặc không đủ ba distractor khác nhau. Preview ghi `AMBIGUOUS_SOURCE_STRUCTURE` hoặc `INSUFFICIENT_DISTINCT_DISTRACTORS`.
- Trong một run, mỗi sense chỉ tạo một câu; context trùng kiến thức ở chủ đề khác được đánh dấu `DUPLICATE_KNOWLEDGE`. Giữ `knowledge_key=vocab.<sense UUID>` để ôn đúng nghĩa.
- Mỗi lesson thuộc một topic/level, chứa tối đa `LessonSize` câu, DB position từ 0. `Limit` là tổng số câu tối đa của run, không phải số từ mỗi chủ đề.
- Nguồn hiện chủ yếu DRAFT/UNVERIFIED. Bản nháp giữ `reviewFlags` và snapshot nguồn cho cả từ mục tiêu và distractor; không tự đổi trạng thái review của từ vựng.

## Dùng trên Windows

Chạy tại thư mục project. Build artifact chuẩn bằng `mvn clean verify`; không dùng `-Preference` để tạo JAR vận hành. Kết nối lấy từ `.env` (Git ignore) hoặc ba biến process `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` đã có. Script dùng chung [launcher](../scripts/Invoke-VocabularyCommand.ps1) với importer, không in mật khẩu và khôi phục biến môi trường sau lệnh.

**1. Xem chủ đề.** Lần đầu cần áp dụng V10 trên database đúng mục tiêu:

```powershell
.\scripts\Generate-VocabularyLessons.ps1 -Action topics -Level B1 -Migrate
```

`-Migrate` là thao tác schema riêng qua Flyway; chỉ dùng khi được phép cập nhật database đó. Những lần sau bỏ cờ này. Preview không ghi dữ liệu nội dung; nếu thêm `-Migrate` thì vẫn có bước cập nhật schema.

**2. Xem trước 20 câu, mỗi lesson tối đa 10 câu:**

```powershell
.\scripts\Generate-VocabularyLessons.ps1 -Action preview -Level B1 `
    -Limit 20 -LessonSize 10 -OutputFile "$env:TEMP\vocabulary-preview.json"
```

Thêm `-TopicId '<UUID lấy từ topics>'` nếu chỉ muốn một chủ đề. Nếu không lọc topic, 20 câu đầu có thể thuộc một hoặc nhiều topic theo thứ tự ổn định. Các file `OutputFile` phải là **file mới trong thư mục đã có**, tránh ghi đè báo cáo đã xem.

**3. Tạo câu hỏi/lesson nháp và giữ request ID:**

```powershell
$generationId = [guid]::NewGuid().ToString()
.\scripts\Generate-VocabularyLessons.ps1 -Action generate -Level B1 `
    -Limit 20 -LessonSize 10 -RequestId $generationId `
    -OutputFile "$env:TEMP\vocabulary-draft.json"
```

Giữ UUID này. Gọi lại cùng UUID và tham số trả run cũ, không thêm câu/lesson. Dùng cùng UUID với tham số khác bị từ chối. Muốn tạo lần biên soạn mới thì dùng UUID mới. Khi cần toàn bộ các từ đủ điều kiện của một level, có thể đặt `Limit=5000`.

Sau generate, dữ liệu đã nằm ở `learning_question_version` với `approved=false`, `learning_lesson` với `published=false`, và các bảng provenance V10. Các bản nháp không vào catalog học, match hoặc Telegram.

**4. Lấy lại báo cáo từ DB bất cứ lúc nào:**

```powershell
.\scripts\Generate-VocabularyLessons.ps1 -Action show -RequestId $generationId `
    -OutputFile "$env:TEMP\vocabulary-review.json"
```

Báo cáo dành cho người vận hành chứa prompt, **đáp án riêng**, distractor, cảnh báo review, nguồn, UUID lesson/câu hỏi và `contentHash`. Không dùng báo cáo này làm response cho người học. Không sửa trực tiếp câu/lesson nháp bằng SQL: publication kiểm tra lại toàn bộ nội dung và tham chiếu so với snapshot.

**5. Sau khi đã duyệt toàn bộ nội dung của run**, dùng đúng `contentHash` trong báo cáo:

```powershell
$reviewedReport = Get-Content -Raw -Encoding UTF8 "$env:TEMP\vocabulary-review.json" | ConvertFrom-Json
.\scripts\Generate-VocabularyLessons.ps1 -Action publish `
    -RequestId $generationId -ReviewedHash $reviewedReport.contentHash `
    -OutputFile "$env:TEMP\vocabulary-published.json"
```

Hash là xác nhận đúng snapshot vừa duyệt, không phải thay thế quá trình duyệt. Nếu cần sửa nội dung, điều chỉnh quy trình biên soạn/tạo run mới; không sửa JSON trong báo cáo rồi mong nó được nạp ngược vào DB. Phiên bản hiện tại chưa có trình biên tập từng draft hoặc publish một phần run.

Publication tạo **UUID/revision mới `approved=true`**, chuyển tham chiếu hiện tại của các lesson trong run rồi publish tất cả trong một transaction. Draft cũ giữ nguyên. Run đã publish gọi lại cùng hash không tạo thêm phiên bản. Sai hash, draft bị sửa hoặc lỗi giữa chừng làm từ chối/rollback toàn bộ publication.

Nếu command thất bại do ghi file sau commit DB, dùng `show` với cùng request ID để kiểm tra trạng thái; đừng tạo UUID mới chỉ vì chưa thấy báo cáo.

## Dùng trên Ubuntu hoặc gọi từ Java

Sau khi build/chuyển JAR chuẩn và export `DB_*` trong shell, có thể gọi trực tiếp:

```bash
java -Dloader.main=com.learningenglish.vocabulary.VocabularyLessonGenerationCommand \
  -cp be-learning-english-0.0.1-SNAPSHOT.jar \
  org.springframework.boot.loader.launch.PropertiesLauncher preview \
  --level B1 --limit 20 --lesson-size 10 --output /tmp/vocabulary-preview.json
```

Các action/flag tương ứng: `topics`, `preview`, `generate --request-id UUID`, `show --request-id UUID`, `publish --request-id UUID --reviewed-hash SHA256`. Topic dùng `--topic-id UUID`; schema dùng `--migrate`. CLI chỉ nhận PostgreSQL được cấu hình rõ ràng; chạy `--help` để xem cú pháp mà không kết nối DB.

Trong Spring, inject `VocabularyLessonGenerationService` để dùng lại:

```java
var specification = new VocabularyLessonGenerator.Specification(
        EnglishLevel.B1, topicId, 20, 10);
var preview = generationService.preview(specification);
var draft = generationService.generate(requestId, specification);
```

Ở bước vận hành khác, sau khi người biên soạn duyệt đúng nội dung:

```java
var published = generationService.publish(requestId, reviewedContentHash);
```

Không gọi publish ngay sau generate như một pipeline tự duyệt. Service chứa đáp án riêng và thao tác nội dung toàn hệ thống, không được gắn trực tiếp vào endpoint cho mọi LEARNER. Nếu cần kích hoạt qua HTTP, bước tiếp theo là thiết kế quyền quản trị nội dung rồi thêm controller dùng service này, validation/quota/audit và Swagger tương ứng. Task này không thay đổi security policy hoặc mở REST quản trị; API học đã có sẽ dùng các lesson sau publication.

## Database và bảo toàn lịch sử học

`vocabulary_generation_run` lưu specification, generator version, plan JSON/hash, trạng thái và dấu vết duyệt. `vocabulary_generated_lesson` giữ danh sách lesson của run. `vocabulary_question_origin` nối context nguồn với câu draft và câu approved, vị trí và lesson.

Generate/publish được tuần tự hóa bằng guard của vocabulary, dùng chung với import; không lấy khóa account/room/Telegram, không có network/file I/O trong transaction. Preview/show dùng transaction đọc với snapshot nhất quán. Chưa có chạy nền hoặc tự seed khi Spring Boot khởi động.

Câu hỏi đã giao cho lượt học/ôn/Telegram vẫn giữ phiên bản cũ. Revision mới không tự thu hồi mọi phiên bản approved cũ khỏi bộ chọn kiến thức; cơ chế retirement là tính năng riêng. Mỗi request mới là một lần biên soạn mới, không tự ghi đè bài cũ.

Sau publication, dùng `GET /api/learning/lessons?area=VOCABULARY&level=B1` với Bearer token và tài khoản đã chọn cấp độ. Topic key là `vocab-<topic UUID>`. API start/submit/result hiện có xử lý lesson/câu hỏi như nội dung biên soạn trước đây, không trả rules trước khi nộp bài.

## Kết quả kiểm chứng

Đã áp dụng V10 và tạo nội dung **DRAFT** trên PostgreSQL local `learning_english`:

| Cấp độ | Câu hỏi nháp | Lesson nháp | Context bỏ qua |
|---|---:|---:|---:|
| B1 | 1.129 | 117 | 193 |
| B2 | 479 | 55 | 285 |
| C1 | 747 | 80 | 189 |
| Tổng | **2.355** | **252** | **667** |

Mỗi lesson tối đa 10 câu. Không có câu được tự động approved hoặc lesson được tự động publish. 667 context bỏ qua gồm 510 cấu trúc chưa rõ, 76 kiến thức lặp trong cùng level/run và 81 trường hợp không đủ distractor. Các mục bỏ qua vẫn nằm trong vocabulary và báo cáo preview.

[GENERATED-RUNS.json](../.ai/tasks/VOCABULARY-GENERATION-001/GENERATED-RUNS.json) chứa request ID và contentHash thật của từng cấp độ. Ví dụ xem lại run B1 hiện có:

```powershell
.\scripts\Generate-VocabularyLessons.ps1 -Action show `
    -RequestId '8989275b-0e35-426e-840b-e254ccfc3691' `
    -OutputFile "$env:TEMP\existing-b1-review.json"
```

`mvn clean verify`: **172 tests passed**; `mvn -Preference clean verify`: **180 tests passed**, không failure/error/skip. Publication và luồng HTTP học/chấm điểm được kiểm thử bằng H2; trên PostgreSQL thật đã chạy migration, preview, generate ba cấp độ, replay, show và replay importer cũ. Chưa xuất bản nội dung nguồn chưa duyệt trên DB local.

Các lệnh/bằng chứng chi tiết trong [RESULT](../.ai/tasks/VOCABULARY-GENERATION-001/RESULT.md). Kiểm thử bao gồm deterministic preview, lọc nguồn, codec/grader, replay, conflict, rollback, concurrent generate/publish, phát hiện tamper và giữ nguyên phiên bản/câu trả lời đã giao.
