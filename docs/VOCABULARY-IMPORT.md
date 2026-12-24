# Kho từ vựng, nhập CSV và đề xuất tạo câu hỏi

Cập nhật tiếp 30/11/2026: chức năng tạo câu hỏi/lesson bằng service và CLI đã được triển khai với V10. Xem [hướng dẫn generation](VOCABULARY-GENERATION.md). Phần đề xuất dưới đây là bối cảnh trước task generation; các API quản trị/biên tập vẫn chưa được thêm.

Cập nhật 30/11/2026 — task `VOCABULARY-IMPORT-001`. Schema mới nằm ở [V9](../src/main/resources/db/migration/V9__create_vocabulary_catalog.sql); bộ nhập ở [vocabulary](../src/main/java/com/learningenglish/vocabulary). Kho này độc lập với nội dung câu hỏi đã xuất bản.

## Mô hình dữ liệu đã triển khai

```mermaid
erDiagram
    vocabulary_source ||--o{ vocabulary_import_batch : imported_as
    vocabulary_import_batch ||--o{ vocabulary_import_record : preserves
    vocabulary_entry ||--o{ vocabulary_sense : has
    vocabulary_entry ||--o{ vocabulary_pronunciation : has
    vocabulary_sense ||--o{ vocabulary_sense_context : classified_as
    vocabulary_topic ||--o{ vocabulary_sense_context : groups
    vocabulary_sense_context ||--o{ vocabulary_import_record : traced_by
    vocabulary_pronunciation |o--o{ vocabulary_import_record : supplied_by
```

| Bảng | Dữ liệu/chức năng |
|---|---|
| `vocabulary_entry` | Mục từ tiếng Anh, dạng chuẩn hóa NFC và khóa tìm kiếm viết thường. Identity giữ chữ hoa/thường để tránh gộp `Polish` với `polish`. |
| `vocabulary_sense` | Từ loại, nghĩa Việt, hash nội dung và trạng thái `DRAFT`/`APPROVED`. Một mục từ có nhiều bản ghi nghĩa. Dữ liệu nhập đều là `DRAFT`. |
| `vocabulary_pronunciation` | Các IPA của mục từ; trường trống không tạo bản ghi IPA giả. Chưa có audio hoặc accent do CSV không cung cấp. |
| `vocabulary_topic` | Chủ đề, gộp khi chỉ khác khoảng trắng/Unicode/chữ hoa thường. |
| `vocabulary_sense_context` | Một nghĩa thuộc nhiều chủ đề/cấp độ, unique `(sense_id, topic_id, english_level)`. Không sao chép nghĩa chỉ vì xuất hiện ở B1 và B2. |
| `vocabulary_source` | Tên nguồn như `project-csv:english_b1.csv`, URL nguồn và mã giấy phép. CSV hiện chưa xác minh nguồn gốc nên URL trống, `license_code=UNVERIFIED`. |
| `vocabulary_import_batch` | Tên file, SHA-256, phiên bản importer, số bản ghi/timestamp. Cùng file/hash/phiên bản chỉ nhập một lần. |
| `vocabulary_import_record` | Từng bản ghi CSV gốc dưới dạng mảng JSON, số thứ tự record, ghi chú chuẩn hóa, liên kết tới context/IPA. Giữ cả dòng trùng và record trống. |
| `vocabulary_import_guard` | Một hàng khóa để hai lần nhập đồng thời không tạo batch/entity trùng. Chỉ module này dùng; không lấy khóa account/room/Telegram. |

Một record nghĩa nguồn có thể còn gộp nhiều nghĩa/từ loại; tên bảng `sense` **không khẳng định dữ liệu CSV đã được tách thành từng nghĩa chuẩn**. Các trường hợp này được giữ nguyên nội dung và ghi chú để biên tập viên tách trước khi duyệt. `noun,verb` biểu thị nguồn gộp hai từ loại, không phải kết quả tự đoán nghĩa.

Không có API tra cứu/quản trị từ vựng mới trong task này. Bộ nhập là công cụ vận hành, dùng JDBC/prepared statements và transaction của Spring hiện có; chưa cần entity JPA/REST cho chức năng chưa được yêu cầu. Không thêm dependency hoặc thay đổi xác thực.

## Dữ liệu CSV và cách xử lý

Ba file UTF-8 **không có header**. Không dùng mặc định `Import-Csv` coi dòng đầu là tên cột.

| File | Tổng record | Record có nội dung | Nhãn cấp độ từ nguồn |
|---|---:|---:|---|
| `english_b1.csv` | 1.322 | 1.322 | B1 |
| `english_b2.csv` | 783 | 781 | B2 |
| `english_c1.csv` | 987 | 987 | C1 |
| Tổng | **3.092** | **3.090** | Chưa xác minh CEFR độc lập |

`record_number` đếm record CSV, có thể khác số dòng vật lý khi một trường có newline. Giữ record đầu `backpack`, `hate`, `apartment buildings (n)`; không đánh rơi chúng thành header.

Các quy tắc có kiểm thử trong [VocabularyCsvNormalizer](../src/main/java/com/learningenglish/vocabulary/VocabularyCsvNormalizer.java):

- B1 bình thường có 4 cột: mục từ, IPA, nghĩa Việt, chủ đề. Hai chủ đề bị tách ở dấu phẩy được ghép chính xác: `sức khỏe, thuốc và bài tập`, `cảm xúc, ý kiến và kinh nghiệm cá nhân`.
- B1 record 85 gộp `dark/light/pale` và ba IPA: giữ nguyên nhóm thay vì tự tạo ba cặp nghĩa, đánh dấu cần duyệt.
- B2 có cột từ loại; các cột `n`, `v` bị tách được giữ thành nhóm từ loại. Không tự chia chuỗi như `sự nghỉ ngơinghỉ ngơi` thành hai nghĩa.
- Các dấu phẩy chưa quote **trong cặp ngoặc của mục từ** được ghép lại theo cân bằng ngoặc: 1 record B2 và 13 record C1. Không ghép tùy ý dựa trên vị trí nghĩa.
- Các nhãn rõ ràng `(n)`, `(v)`, `(adj)`, `(adv)`, `(collocation)`, `(n & adj)`, `(n & v)` được chuyển sang từ loại. Ngoặc ghi chú cách dùng như `(painting, cooking…)` được giữ.
- Thiếu IPA/từ loại thì để thiếu/`unknown` và ghi chú. Không suy đoán từ loại, không tạo phiên âm, không dịch lại nghĩa đã có.
- Unknown layout/UTF-8 lỗi/CSV quote lỗi làm dừng **trước khi nhập**. Không âm thầm bỏ dòng. Reader hỗ trợ quote, dấu phẩy, newline trong trường, BOM và cột rỗng cuối.

Toàn bộ file được đọc, hash và kiểm tra trước transaction. Sau đó cả nhóm ba file được nhập trong **một transaction dữ liệu**: lỗi ở file sau sẽ rollback cả dữ liệu của file trước. Migration schema là bước riêng; schema V9 có thể đã tồn tại nếu bước import dữ liệu thất bại.

Kết quả kiểm thử với bộ file hiện tại: **2.721 mục từ, 2.943 bản ghi nghĩa, 42 chủ đề, 3.022 context, 1.566 IPA**, giữ đủ 3.092 record nguồn. Các lần lặp đúng nội dung dùng chung mục từ/nghĩa/context, nhưng không làm mất provenance. Các số này là tổng của bộ CSV khi nhập vào kho trống; DB có dữ liệu từ nguồn khác có thể có tổng lớn hơn.

## Chạy nhập trên PostgreSQL local

1. Build artifact chuẩn: `mvn clean verify`. Không dùng artifact profile `reference` cho vận hành.
2. Kiểm tra CSV, không kết nối DB:

```powershell
.\scripts\Import-Vocabulary.ps1 -CheckOnly
```

3. Điền kết nối local trong `.env` ở gốc repository. File này được Git ignore; không commit hoặc gửi mật khẩu trong chat. Chỉ ba dòng sau cần cho importer:

```dotenv
DB_URL=jdbc:postgresql://localhost:5432/learning_english
DB_USERNAME=YOUR_LOCAL_ROLE
DB_PASSWORD=YOUR_LOCAL_PASSWORD
```

`src/main/resources/application.yml` cũng lấy ba biến này, nhưng **Spring Boot không tự đọc `.env`**. [Import-Vocabulary.ps1](../scripts/Import-Vocabulary.ps1) có loader riêng chỉ đọc ba khóa DB, không thực thi file như PowerShell và khôi phục environment của process sau khi chạy. Có thể dùng `-EnvFile <đường dẫn>` hoặc export ba biến trong process thay vì file.

4. Xem migration V9 và xác nhận connection trỏ DB local đúng mục tiêu. Khi DB đang ở V8, chạy:

```powershell
.\scripts\Import-Vocabulary.ps1 -Migrate
```

Lệnh áp dụng các migration còn thiếu bằng Flyway, rồi nhập CSV; không khởi động HTTP/JWT/worker. DB đã ở V9 thì không cần cho phép migrate:

```powershell
.\scripts\Import-Vocabulary.ps1
```

Chạy lại lần hai phải báo `replayed=true` cho cả ba batch và giữ nguyên số bản ghi. File thay đổi byte sẽ tạo batch audit mới; nội dung cũ **không bị xóa/ghi đè**, các entity trùng được dùng lại. Đây là nhập bổ sung, không phải đồng bộ xóa những từ đã biến mất khỏi CSV.

Nếu dùng terminal không phải PowerShell, entry point đóng gói là `com.learningenglish.vocabulary.VocabularyImportCommand`, gọi bằng Spring Boot `PropertiesLauncher`:

```powershell
java '-Dloader.main=com.learningenglish.vocabulary.VocabularyImportCommand' `
    -cp target/be-learning-english-0.0.1-SNAPSHOT.jar `
    org.springframework.boot.loader.launch.PropertiesLauncher data --check
```

Bỏ `--check` để nhập bằng `DB_*` đã đặt, thêm `--migrate` khi được phép áp dụng schema. Không cần JWT_SECRET cho command riêng này. Khi có lỗi, command trả exit code khác 0 và không in JDBC exception chain chứa thông tin kết nối; kiểm tra nguyên nhân ở máy trong phạm vi riêng.

## Nhập danh sách collocation (V14)

Nguồn The Academic Collocation List chỉ có cụm từ và từ loại, không có nghĩa, cấp độ hay chủ đề. Vì vậy mỗi cụm được lưu vào `vocabulary_entry` cùng một dòng chi tiết trong [`vocabulary_collocation`](../src/main/resources/db/migration/V14__create_vocabulary_collocation.sql), chưa có `vocabulary_sense`. Các cụm này chưa hiện trong tra cứu hoặc bài học cho đến khi có nghĩa.

File đầu vào là CSV UTF-8 có header 10 cột:

```csv
"source_no","headword","word_1","pos_1","word_2","pos_2","phrase_pos","pattern","source_key","license_code"
```

`pos_1`/`pos_2` nhận `noun`, `verb`, `past_participle`, `adjective`, `adverb`; `phrase_pos` nhận `noun`, `verb`, `adjective`, `adverb`. `pattern` được để trống. `headword` và `source_no` không được trùng trong file, và mỗi file chỉ có một `source_key`.

```powershell
# Chỉ kiểm tra file, không kết nối DB
.\scripts\Import-Collocations.ps1 -CsvFile <đường dẫn CSV> -CheckOnly

# Áp dụng migration còn thiếu rồi nhập; bỏ -Migrate nếu DB đã ở V14
.\scripts\Import-Collocations.ps1 -CsvFile <đường dẫn CSV> -Migrate
```

Cả file được nhập trong một transaction. Chạy lại cùng file báo `inserted=0`. Nếu nội dung của một cụm đã nhập bị đổi, hoặc `source_no` được gán cho cụm khác, lệnh báo lỗi và không ghi gì.

```sql
-- Mọi cụm có "research", kèm nghĩa nếu đã có
SELECT e.headword, c.phrase_pos, c.pattern, s.meaning_vi
FROM vocabulary_collocation c
JOIN vocabulary_entry e ON e.id = c.entry_id
LEFT JOIN vocabulary_sense s ON s.entry_id = e.id
WHERE 'research' IN (c.word_1, c.word_2)
ORDER BY e.headword;
```

## Truy vấn kiểm tra

Mở Query Tool của pgAdmin/DBeaver ở database local:

```sql
-- Xem từng file, checksum và khả năng giữ đủ nguồn.
SELECT b.file_name, b.file_sha256, b.importer_version,
       b.record_count, b.nonblank_count, COUNT(r.record_number) AS saved_records
FROM vocabulary_import_batch b
JOIN vocabulary_import_record r ON r.batch_id = b.id
GROUP BY b.id, b.file_name, b.file_sha256, b.importer_version,
         b.record_count, b.nonblank_count
ORDER BY b.file_name;

-- Xem một mục từ ở nhiều cấp độ/chủ đề.
SELECT e.id AS entry_id, e.headword, s.id AS sense_id,
       s.part_of_speech, s.meaning_vi, s.review_status,
       c.english_level, t.title AS topic
FROM vocabulary_entry e
JOIN vocabulary_sense s ON s.entry_id = e.id
JOIN vocabulary_sense_context c ON c.sense_id = s.id
JOIN vocabulary_topic t ON t.id = c.topic_id
WHERE e.lookup_text = 'bank'
ORDER BY s.id, c.english_level, t.title;

-- Hàng cần xử lý cấu trúc/tách nghĩa, không liệt kê mọi dòng chỉ thiếu IPA.
SELECT b.file_name, r.record_number, r.raw_fields_json, r.normalization_notes_json
FROM vocabulary_import_record r
JOIN vocabulary_import_batch b ON b.id = r.batch_id
WHERE r.normalization_notes_json LIKE '%REQUIRE_REVIEW%'
   OR r.normalization_notes_json LIKE '%JOINED_%'
ORDER BY b.file_name, r.record_number;
```

Khóa/hash nội dung là identity của dữ liệu nhập; không sửa trực tiếp headword/nghĩa mà giữ hash cũ. Khi biên tập tách nghĩa, cần workflow tạo sense mới và ghi provenance; giữ được đường truy vết tới nguồn cũ. Task này mới cung cấp import và schema, chưa cung cấp giao diện biên tập.

## Đề xuất tạo câu hỏi từ kho từ vựng

Đây là **đề xuất triển khai tiếp**, chưa tự sinh hoặc xuất bản câu hỏi. Dữ liệu nguồn đang `DRAFT`, nhiều nghĩa gộp, thiếu ví dụ và CEFR chưa được duyệt. Không nên tạo 3.000 câu trắc nghiệm rồi tự đặt `approved=true`.

### Luồng đề xuất

1. Chọn khoảng 100–200 sense B1/B2 theo một chủ đề. Tách nghĩa/từ loại, sửa lỗi dính chữ và chọn headword/biến thể được phép. Xác nhận nguồn/giấy phép và cấp độ trước khi duyệt.
2. Soạn câu ví dụ tiếng Anh cho **đúng sense**, rồi tạo bản nháp câu hỏi. Lưu riêng generator version/prompt/model nếu dùng LLM, để có thể đối chiếu và tái tạo; không gọi dịch/LLM trong transaction DB.
3. Kiểm tra cấu trúc bằng `QuestionCodec`, chấm thử bằng `QuestionGrader`, kiểm tra đáp án duy nhất và không lộ key trong prompt. Có người duyệt độ đúng nghĩa, ngữ pháp, mức độ và phương án nhiễu.
4. Khi duyệt xong mới tạo `learning_question_version` với UUID/revision mới và `approved=true`. Tạo bài 10–20 câu, cùng `VOCABULARY`/level, gắn vào `learning_lesson_question` theo vị trí 0..N-1, rồi publish.
5. Câu hỏi đã giao giữ phiên bản cũ. Sửa nội dung tạo revision mới; không update đáp án/giải thích của phiên bản đang được học/ôn/Telegram tham chiếu.

### Nên bắt đầu bằng dạng nào?

| Dạng đã có trong backend | Dữ liệu cần bổ sung | Cách tạo và điểm phải duyệt |
|---|---|---|
| `SINGLE_CHOICE`: Anh → nghĩa Việt | 1 sense rõ ràng; 3 nghĩa nhiễu | Cùng từ loại/chủ đề/cấp độ, độ dài tương tự; loại đồng nghĩa hoặc bản dịch gần nghĩa cũng đúng. Không dùng chính một nghĩa khác cũng đúng của cùng từ làm nhiễu khi prompt không có ngữ cảnh. |
| `TEXT_INPUT`: điền từ trong câu | Câu ví dụ, vị trí trống, các đáp án chấp nhận | Hợp cho collocation/cụm từ. Chỉ chấp nhận từ mục tiêu khi ngữ cảnh loại được từ khác; bổ sung biến thể thật sự đúng. |
| `WORD_ASSEMBLY`: ghép chữ | Headword đơn, tiles và thứ tự chữ | Dễ tạo cho từ không có ngoặc/slash/chú thích. Cần ID tile riêng khi một chữ lặp, và kiểm tra đầu ra đúng `acceptedText`. |
| `SINGLE_CHOICE`: chọn từ phù hợp câu | Câu ví dụ và các từ nhiễu | Đáp án cùng từ loại và dạng ngữ pháp; kiểm tra không có hai từ đều hợp ngữ cảnh. |
| Nghe/phát âm | Audio hợp lệ, quyền dùng audio; transcript khi listening | CSV chỉ có IPA, **IPA không phải audio**. Chưa nên tạo listening/self-recording từ bộ file này nếu chưa có media. |

Không dịch nghĩa Việt → một từ Anh duy nhất mà thiếu câu/ngữ cảnh, vì nhiều từ đồng nghĩa đều có thể đúng. Với `TEXT_INPUT`, không đưa toàn bộ `headword (usage...)` làm đáp án. Nhóm `dark/light/pale`, `noun,verb` hoặc nghĩa dính chữ cần xử lý thủ công trước.

### Ánh xạ và provenance của câu hỏi

- `knowledge_key`: đề xuất `vocab.<sense UUID>`; cùng sense dùng chung key giữa các dạng bài để ôn tập đúng kiến thức. Không dùng một key cho mọi nghĩa của cùng headword.
- `question_key`: đề xuất `vocab.<sense UUID>.choice-vi` hoặc `.cloze`; `revision` tăng khi xuất bản nội dung mới của cùng dạng câu.
- `knowledge_title`: tiêu đề ngắn bằng tiếng Việt, không sao chép nguyên trường nghĩa dài quá 200 ký tự.
- Thêm bảng **đề xuất** `vocabulary_question_origin(question_version_id, sense_id, context_id, generator_version, reviewed_by, reviewed_at)` ở migration sau. Một UUID phiên bản câu hỏi liên kết sense/context đã dùng để sinh, cùng metadata duyệt. Bảng này **chưa có trong V9**.
- Nên thêm kho draft có workflow duyệt trong task sinh câu hỏi; không đặt draft câu hỏi đã duyệt giả vào bảng câu hỏi chính. `published=false` của bài không cách ly một câu `approved=true` khỏi bộ chọn match/Telegram.

Ví dụ nội dung có thể sinh sau khi duyệt cho `backpack`/nghĩa `Ba lô`: prompt “Chọn nghĩa phù hợp của backpack trong câu: I put my books in my backpack.”, đáp án “Ba lô”; các đáp án nhiễu phải qua kiểm tra không đồng nghĩa. Đây là ví dụ biên soạn, không phải một câu đã ghi vào DB.

JSON bản nháp theo cấu trúc `QuestionDefinition` hiện có:

```json
{
  "type": "SINGLE_CHOICE",
  "prompt": {
    "instruction": "Chọn nghĩa phù hợp của từ backpack trong câu.",
    "text": "I put my books in my backpack.",
    "context": null,
    "options": [
      {"id": "a", "text": "Ba lô"},
      {"id": "b", "text": "Thắt lưng"},
      {"id": "c", "text": "Vòng tay"},
      {"id": "d", "text": "Nút áo"}
    ],
    "tiles": [],
    "sentences": [],
    "errorSegments": [],
    "audioUrl": null
  },
  "rules": {
    "acceptedText": [],
    "correctOptionIds": ["a"],
    "acceptedOrders": [],
    "correctEvidenceIds": [],
    "errorSegmentId": null,
    "caseSensitive": false,
    "ignoreTerminalPunctuation": false
  },
  "explanation": "Backpack là ba lô, thường được đeo trên lưng.",
  "example": "I put my books in my backpack.",
  "transcript": null
}
```

Hợp đồng JSON chi tiết xem [QuestionDefinition](../src/main/java/com/learningenglish/learning/QuestionDefinition.java), [QuestionCodec](../src/main/java/com/learningenglish/learning/QuestionCodec.java), [QuestionGrader](../src/main/java/com/learningenglish/learning/QuestionGrader.java) và [hướng dẫn nội dung học](VOCABULARY-DATA.md).

## Kết quả thực thi

Đã nâng **database local `learning_english` từ V8 lên V9** và nhập đủ ba CSV trên PostgreSQL 18.7 ngày 30/11/2026. Tổng thực tế trùng số kiểm thử ở trên; lần chạy lại cả ba batch đều `replayed=true`. Dữ liệu tài khoản/học hiện có giữ nguyên số lượng; chưa sinh câu hỏi.

`mvn clean verify`: **158 tests passed**; `mvn -Preference clean verify`: **166 tests passed**, không failure/error/skip. Profile reference từng phát hiện một assertion cũ kỳ vọng V8; đã cập nhật sang V9 và chạy lại thành công. Đã dựng lại JAR chuẩn sau kiểm thử và dùng JAR này để nhập.

Flyway hiện tại cảnh báo PostgreSQL 18 mới hơn mức đã được phiên bản thư viện này xác nhận hỗ trợ; migration/import/replay local đều đã chạy thành công. Task không nâng dependency. Xem [RESULT của task](../.ai/tasks/VOCABULARY-IMPORT-001/RESULT.md) để biết đầy đủ lệnh và bằng chứng.
