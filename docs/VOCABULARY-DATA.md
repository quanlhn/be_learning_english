# Nguồn từ điển và cách thêm dữ liệu từ vựng

**Cập nhật 30/11/2026:** project đã bổ sung kho từ vựng riêng bằng V9 và bộ nhập CSV. Xem [schema/nhập CSV/đề xuất sinh câu hỏi](VOCABULARY-IMPORT.md). Các mô tả “chưa có kho từ điển” bên dưới là khảo sát trước task `VOCABULARY-IMPORT-001`; hợp đồng câu hỏi học vẫn giữ nguyên.

Kiểm tra source và nguồn web ngày **30/11/2026**. Tài liệu này dành cho cấu trúc hiện tại của repository: Java 17, Spring Boot 3.5.16, Maven, PostgreSQL, Flyway và JPA. Các lệnh nhập bên dưới dành cho database local/test riêng.

Khuyến nghị: bắt đầu bằng **Kaikki/Wiktionary**, ưu tiên nghĩa tiếng Việt có sẵn; chỉ dịch phần còn thiếu. Giữ dữ liệu từ điển thô ở ngoài bảng nghiệp vụ, chọn nghĩa rồi biên soạn thành câu hỏi. Có thể đưa bài từ vựng vào ứng dụng ngay bằng ba bảng hiện có. Nếu cần chức năng tra từ đầy đủ, cần thiết kế thêm mô hình từ điển ở một task khác.

## 1. Database hiện đang lưu “từ mới” như thế nào?

Repository **chưa có bảng từ điển riêng** cho từ, từ loại, phiên âm, nghĩa Anh–Việt hoặc nguồn dữ liệu. Dữ liệu hiện phục vụ học và chấm câu hỏi. Source quyết định cấu trúc là [migration V3](../src/main/resources/db/migration/V3__create_learning_and_review_inbox.sql), [QuestionVersion](../src/main/java/com/learningenglish/learning/QuestionVersion.java), [LearningLesson](../src/main/java/com/learningenglish/learning/LearningLesson.java), [QuestionDefinition](../src/main/java/com/learningenglish/learning/QuestionDefinition.java).

```mermaid
erDiagram
    learning_lesson ||--o{ learning_lesson_question : contains
    learning_question_version ||--o{ learning_lesson_question : referenced_by
    learning_lesson ||--o{ learning_attempt : practised_as
    learning_attempt ||--o{ learning_attempt_question : pins
    learning_question_version ||--o{ learning_attempt_question : frozen_reference
    learning_attempt ||--o{ learning_submission : receives
    learning_question_version ||--o{ learning_submission : graded_with
```

| Bảng/trường | Vai trò và quy tắc khi nhập |
|---|---|
| `learning_lesson` | Bài học: UUID, `title` ≤160 ký tự, `objective`, `example`, `topic_key` ≤80, `topic_title` ≤160, `area`, `english_level`, `published`. Chỉ bài đã publish xuất hiện trong catalog. |
| `learning_question_version` | Câu hỏi có UUID, `question_key` ≤120, `revision > 0`, `knowledge_key` ≤120, `knowledge_title` ≤200, `area`, `english_level`, `approved`, `definition_json`. Cặp `(question_key, revision)` duy nhất. |
| `learning_lesson_question` | Gắn phiên bản câu hỏi vào bài. `position` lưu DB bắt đầu từ **0**, liên tục; mỗi bài không lặp cùng UUID câu hỏi. |
| `learning_attempt_question` | Phiên bản đã giao cho lượt học. Không nhập/sửa bảng này để tạo từ mới. |
| `learning_submission`, `review_item` và các bảng review/match/telegram | Kết quả, lịch sử, lịch ôn và nội dung đã giao do ứng dụng quản lý. Không seed các bảng này từ dữ liệu từ điển. |

Với từ vựng, đặt `area = 'VOCABULARY'`. Cấp độ hiện chỉ nhận **B1, B2, C1, C2**; A1/A2 chưa được hỗ trợ. Một bài phải có **1–50 câu**, cùng khu học và cấp độ với bài, tất cả được duyệt và JSON hợp lệ. Đây là kiểm tra trong [LearningService.validateLesson](../src/main/java/com/learningenglish/learning/LearningService.java), không phải tất cả đều được SQL constraint bảo vệ.

`definition_json` là **TEXT chứa JSON riêng của hệ thống**, không phải JSON tùy ý từ nhà cung cấp. Ví dụ câu hỏi `TEXT_INPUT`:

```json
{
  "type": "TEXT_INPUT",
  "prompt": {
    "instruction": "Điền từ phù hợp vào chỗ trống.",
    "text": "We need to ___ a decision today.",
    "context": null,
    "options": [],
    "tiles": [],
    "sentences": [],
    "errorSegments": [],
    "audioUrl": null
  },
  "rules": {
    "acceptedText": ["make"],
    "correctOptionIds": [],
    "acceptedOrders": [],
    "correctEvidenceIds": [],
    "errorSegmentId": null,
    "caseSensitive": false,
    "ignoreTerminalPunctuation": true
  },
  "explanation": "Dùng cụm make a decision, không dùng do a decision.",
  "example": "We need to make a decision today.",
  "transcript": null
}
```

Tiếng Việt hiện nằm trong `knowledge_title`, nội dung hướng dẫn/ngữ cảnh và `explanation`; chưa có cột `meaning_vi`. `rules` là đáp án riêng, không gửi cho người học trước khi nộp. Muốn hiển thị nghĩa trước khi trả lời phải biên soạn nó trong `prompt`, tránh để lộ chính đáp án cần kiểm tra. Các dạng câu hỏi khác xem [QuestionType](../src/main/java/com/learningenglish/learning/QuestionType.java) và [QuestionCodec](../src/main/java/com/learningenglish/learning/QuestionCodec.java).

## 2. Nên lấy từ điển ở đâu?

### Ưu tiên: Kaikki và Wiktionary

| Nguồn | Có tiếng Việt? | Cách lấy và đánh giá cho project |
|---|---|---|
| [Kaikki: raw data](https://kaikki.org/dictionary/rawdata.html), mục **Vietnamese vi-extract.jsonl.gz** | Có thể lấy mục từ tiếng Anh được giải thích bằng tiếng Việt từ bản Wiktionary tiếng Việt. Cần kiểm tra mẫu và lọc ngôn ngữ mục từ. | JSONL thuận tiện hơn tự parse wiki. Đây là hướng thử đầu tiên để giảm lượng cần dịch; chưa đo độ phủ hoặc chất lượng toàn bộ dump. |
| [Kaikki: English dictionary](https://kaikki.org/dictionary/English/index.html), raw data từ **English-language edition** | Một số nghĩa có bản dịch `vi`; không phải nghĩa nào cũng có. | Dùng khi cần bổ sung định nghĩa Anh, dạng từ, phiên âm hoặc dữ liệu còn thiếu. Raw toàn bộ edition chứa nhiều ngôn ngữ, phải lọc mục từ `en`. |
| [Wiktionary tiếng Việt: bank](https://vi.wiktionary.org/wiki/bank), [dump chính thức](https://dumps.wikimedia.org/viwiktionary/latest/) | Có giải nghĩa tiếng Việt cho các mục từ tiếng Anh. | Lấy dump `pages-articles.xml.bz2` nếu cần tự xử lý nguồn gốc; XML chứa wikitext/template, không phải dữ liệu app nhập thẳng. |
| [Free Dictionary API](https://dictionaryapi.dev/) | Endpoint tiếng Anh không cung cấp bản dịch Việt theo hợp đồng minh họa. | Thích hợp tra bổ sung một danh sách nhỏ qua `GET /api/v2/entries/en/{word}`; không mặc định dùng như bulk dump. |
| [Princeton WordNet](https://wordnet.princeton.edu/) | Nguồn tiếng Anh; cần dịch bổ sung. | Hữu ích cho nghĩa, nhóm đồng nghĩa và quan hệ từ; không thay thế toàn bộ dữ liệu học. [Giấy phép và dùng thương mại](https://wordnet.princeton.edu/license-and-commercial-use). |

Kaikki có cả dữ liệu raw và dữ liệu đã xử lý. Trang English hiện khuyến nghị raw cho người tự xử lý; các bản postprocessed được đánh dấu deprecated. Ví dụ [bank trên Kaikki](https://kaikki.org/dictionary/English/meaning/b/ba/bank.html) có bản dịch “ngân hàng” cho nghĩa tổ chức tài chính và “bờ” cho nghĩa ven sông. Không gom tất cả vào cùng một nghĩa.

**Phân biệt quan trọng:** [Kaikki `/dictionary/Vietnamese/`](https://kaikki.org/dictionary/Vietnamese/index.html) là các **mục từ tiếng Việt từ bản Wiktionary tiếng Anh**. Nó không đồng nghĩa với từ điển Anh–Việt. Để tìm mục từ Anh với giải nghĩa Việt, thử **raw Vietnamese edition** ở bảng trên.

Không chọn một bản “Anh–Việt JSON” trên GitHub/Kaggle chỉ vì tải được: phải lần ngược nguồn, giấy phép dữ liệu và ngày cập nhật. Các URL cũ của Free Vietnamese Dictionary Project tại Leipzig trả 404 trong lần kiểm tra này; chưa xác minh được bộ tải chính thức đang hoạt động nên không lấy làm hướng nhập chính. Với Cambridge/Oxford/Lạc Việt/Glosbe, chỉ sử dụng khi điều khoản/API/hợp đồng của nguồn cho phép việc thu thập và tái sử dụng dự định; tài liệu này không coi HTML công khai là quyền sao chép hàng loạt.

### Giấy phép và nguồn gốc cần đi cùng dữ liệu

Văn bản Wiktionary được công bố theo CC BY-SA 4.0 và GFDL; việc tái sử dụng cần tuân thủ điều khoản tương ứng. Lưu link mục từ, revision/dump, giấy phép và thông tin ghi công; nội dung chuyển thể cần xét yêu cầu chia sẻ tương tự. Âm thanh/hình ảnh phải kiểm tra giấy phép của **từng tệp**. Giấy phép code của extractor/API không tự cấp quyền cho dữ liệu. Đối chiếu [Wiktionary:Copyrights](https://en.wiktionary.org/wiki/Wiktionary:Copyrights) và [Wikimedia Terms of Use, mục 7](https://foundation.wikimedia.org/wiki/Policy:Terms_of_Use#7._Licensing_of_Content).

Hệ thống hiện chưa có trường attribution trong model/API. Manifest bên ngoài giúp truy vết, nhưng chưa tự đáp ứng phần ghi công khi phân phối nội dung cho người học. Trước khi phát hành dữ liệu được tái sử dụng, bố trí phần credits/giấy phép đi kèm ứng dụng hoặc nội dung và giữ thông tin sửa đổi. Dịch bằng máy cũng không tự loại bỏ điều kiện của nguồn gốc.

## 3. Quy trình tải, chuẩn hóa và chọn nghĩa

Pipeline đề xuất; repository **chưa triển khai crawler/importer tự động**:

```text
Dump/API → raw + checksum + license → từng nghĩa chuẩn hóa
         → ưu tiên bản dịch Việt đúng nghĩa → dịch phần thiếu
         → duyệt nghĩa/cấp độ → biên soạn câu hỏi → kiểm tra JSON
         → SQL theo batch + manifest → DB local/test → thử API → duyệt phát hành
```

1. Thử trước khoảng 100–300 mục từ phục vụ chủ đề B1/B2 cụ thể. Đếm số nghĩa có tiếng Việt và số cần dịch trước khi chọn nguồn cho quy mô lớn.
2. Tải dump một lần, xử lý offline. Ghi URL, thời điểm, ngày dump, SHA-256 và phiên bản extractor. Với API, cache theo từ/nguồn, tuân thủ giới hạn nguồn, retry có backoff khi 429/5xx; không quay vòng request liên tục.
3. Đọc JSONL theo dòng, không nạp toàn bộ dump vào RAM. Lọc `lang_code == "en"` khi trường này tồn tại; kiểm tra schema thực tế của edition trước khi viết adapter. Chuẩn hóa Unicode NFC, khoảng trắng; giữ nguyên cách viết gốc và lưu khóa tìm kiếm riêng. Không tự gộp từ riêng với từ thường khi viết hoa có ý nghĩa.
4. Tách theo từ loại và **nghĩa**, không chỉ theo từ. `bank.n.financial` và `bank.n.river-edge` cần khóa riêng. Tách dạng biến đổi, từ cổ, tên riêng hoặc nghĩa chuyên ngành khỏi danh sách học phổ thông để người biên soạn quyết định.
5. Bản tiếng Anh có thể chứa bản dịch ở `senses[].translations` hoặc `translations` cấp entry. Lọc `code == "vi"` (hoặc `lang_code` theo schema), lấy `word` và giữ nhãn `sense`. Bản dịch cấp entry chưa được ghép nghĩa chắc chắn phải đưa vào hàng chờ duyệt, không gán cho mọi sense. Xem [schema Wiktextract](https://github.com/tatuylonen/wiktextract#translations).
6. Với Vietnamese edition, kiểm tra `senses[].glosses` có thực sự là giải nghĩa Việt cho entry tiếng Anh. Thiếu dữ liệu hoặc chưa rõ quan hệ nghĩa thì đánh dấu thiếu, không tự suy ra từ vị trí mảng.
7. Cấp độ CEFR do người biên soạn xác nhận theo **nghĩa và bài tập**. Không tự gán mọi từ tải về thành B2 hoặc suy CEFR trực tiếp từ tần suất.

Lệnh tải tùy chọn, do người vận hành chạy sau khi chọn nơi lưu; không chạy trong build/backend:

```powershell
$rawDir = Join-Path $env:TEMP 'learning-english-dictionary-raw'
New-Item -ItemType Directory -Force -Path $rawDir | Out-Null
$dumpPath = Join-Path $rawDir 'vi-extract.jsonl.gz'
Invoke-WebRequest -Uri 'https://kaikki.org/dictionary/downloads/vi/vi-extract.jsonl.gz' -OutFile $dumpPath
Get-FileHash -LiteralPath $dumpPath -Algorithm SHA256
```

Link `latest`/download có thể thay đổi nội dung; ghi lại checksum và ngày tải. Nếu URL đổi, lấy link Vietnamese edition từ [trang raw data](https://kaikki.org/dictionary/rawdata.html). Không commit dump lớn vào Git hoặc đặt dump trong `src/main/resources`.

Để thử vài mục từ trực tiếp, MediaWiki có [API parse](https://www.mediawiki.org/wiki/API:Parsing_wikitext), ví dụ `https://vi.wiktionary.org/w/api.php?action=parse&page=bank&prop=wikitext&format=json`. Phản hồi vẫn là wikitext, cần xử lý template và các phần ngôn ngữ; không dùng regex đơn giản để coi mọi dòng là nghĩa Anh–Việt.

### Hồ sơ trung gian cần lưu

Đây là **định dạng đề xuất ngoài DB**, không phải DTO/import API hiện có. Ví dụ minh họa tự biên soạn, chưa xác nhận CEFR và không phải bản ghi đã crawl:

```json
{
  "entry_key": "en.make-a-decision.phrase.deciding",
  "headword": "make a decision",
  "part_of_speech": "phrase",
  "sense_key": "deciding",
  "definition_en": "Decide what to do.",
  "meaning_vi": "đưa ra quyết định",
  "example_en": "We need to make a decision today.",
  "level_candidate": "B2",
  "source": {
    "name": "internal-author",
    "url": null,
    "revision": null,
    "retrieved_at": "2026-11-30",
    "license": "internal-review-required"
  },
  "translation": {
    "origin": "human",
    "provider": null,
    "model_version": null,
    "status": "needs_review"
  },
  "review_status": "draft"
}
```

Đối với bản ghi bên ngoài, thay `source` bằng dữ liệu thật; không để nhãn `internal-author` cho nội dung sao chép. Manifest xuất bản cần ánh xạ `entry_key`/sense nguồn → `knowledge_key` → `question_key`, revision và UUID phiên bản. Giữ nguyên ánh xạ khi chạy lại để phát hiện trùng và truy nguồn. Chỉ sinh UUID mới khi tạo đối tượng/phiên bản mới; không sinh lại toàn bộ UUID mỗi lần retry import.

## 4. Nếu thiếu tiếng Việt thì dịch bằng gì?

| Phương án | Áp dụng | Điều kiện |
|---|---|---|
| [Google Cloud Translation](https://docs.cloud.google.com/translate/docs/languages) | API hỗ trợ `en` và `vi`; phù hợp dịch định nghĩa/ví dụ theo batch. | Cần project, xác thực, ngân sách/quota. Xem [REST dịch văn bản](https://docs.cloud.google.com/translate/docs/translate-text). Kiểm tra giá hiện hành trước khi chạy lượng lớn; không gọi dịch trong transaction DB. |
| [LibreTranslate](https://docs.libretranslate.com/guides/supported_languages/) / Argos | Tự host để chạy dịch bên ngoài backend hiện tại. Danh sách model có cặp `en → vi`. | Instance phải thực sự cài model; kiểm tra `GET /languages`, vì không phải instance nào cũng bật mọi cặp. Xem [API usage](https://docs.libretranslate.com/guides/api_usage/). Chất lượng cần đánh giá trên mẫu của project. |
| Biên tập viên/người dịch; LLM hỗ trợ bản nháp | Hợp với từ đa nghĩa, thành ngữ, nghĩa chuyên ngành và giải thích bài tập. | Yêu cầu đúng nghĩa đầu vào, đầu ra có cấu trúc, không tự thêm nghĩa/CEFR; người biên soạn duyệt trước khi publish. Đây là cách đề xuất, chưa tích hợp nhà cung cấp nào. |

Khi dịch, gửi **từ + từ loại + định nghĩa đúng nghĩa + câu ví dụ**. Không dịch riêng `bank` rồi áp bản dịch đó cho mọi nghĩa. Giữ nguyên câu tiếng Anh và đáp án dùng chấm; bản dịch Việt là trường bổ sung. Cache theo hash của nguồn/nghĩa/nội dung đích/provider/model để không trả tiền hoặc dịch lại cùng dữ liệu.

Ví dụ gọi LibreTranslate **đã được cài và chạy riêng ở localhost:5000**, không phải endpoint của Spring Boot này:

```powershell
$languages = Invoke-RestMethod -Uri 'http://localhost:5000/languages'
$languages | Where-Object { $_.code -eq 'en' } | Select-Object code, targets
# Chỉ tiếp tục khi targets có vi.
$translationBody = @{
    q = 'In the phrase make a decision: decide what to do.'
    source = 'en'
    target = 'vi'
    format = 'text'
} | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri 'http://localhost:5000/translate' `
    -ContentType 'application/json; charset=utf-8' `
    -Body ([System.Text.Encoding]::UTF8.GetBytes($translationBody))
```

Nếu instance yêu cầu API key thì thêm theo cấu hình của instance, lấy từ biến môi trường; không ghi key vào SQL/Git. Kết quả vẫn là bản nháp `needs_review`. Duyệt độ đúng nghĩa, tiếng Việt tự nhiên, dấu câu, từ loại, ví dụ và tính duy nhất của đáp án. Chưa chạy API dịch hay đo chất lượng trong task này.

## 5. Cách thêm dữ liệu vào database hiện tại

### 5.1. Thử format bằng dữ liệu mẫu có sẵn

1. Làm theo [chạy local](LOCAL-DEVELOPMENT.md) để tạo PostgreSQL **scratch local/test riêng**, cấu hình và khởi động backend cho Flyway chạy đến schema hiện tại. Không tự tạo bảng bằng Hibernate hoặc sửa V3 đã áp dụng.
2. Mở và đọc [examples/learning-content.sql](../examples/learning-content.sql). File gồm một bài Vocabulary B2 và một bài Reading C1, là ví dụ kỹ thuật; không phải giáo trình đã duyệt. Import mẫu này vào DB scratch chỉ một lần.
3. Nếu có `psql` trong PATH, chạy từ thư mục gốc repository. Tự điền host/port/user/database **scratch** đã tạo; password nhập qua prompt, không đặt trong command:

```powershell
# Bước đọc trước: xác nhận đây là DB scratch đúng mục tiêu.
psql -X -h localhost -p 5432 -U YOUR_LOCAL_USER -d YOUR_SCRATCH_DB -W `
    -c 'SELECT current_database(), current_user, inet_server_addr(), inet_server_port();'

# Sau khi đối chiếu đúng DB scratch:
$env:PGCLIENTENCODING = 'UTF8'
psql -X -h localhost -p 5432 -U YOUR_LOCAL_USER -d YOUR_SCRATCH_DB -W `
    -v ON_ERROR_STOP=1 -f .\examples\learning-content.sql
if ($LASTEXITCODE -ne 0) { throw 'Import thất bại; kiểm tra lỗi trước khi thử lại.' }
```

`DB_URL` của Spring có dạng `jdbc:postgresql:...`; không truyền nguyên JDBC URL cho `psql`. Nếu dùng DBeaver/pgAdmin, mở connection đúng DB scratch, SQL editor UTF-8, chạy cả file trong transaction và rollback nếu có lỗi. File đã có `BEGIN`/`COMMIT`; không cần `psql --single-transaction` bên ngoài.

File dùng UUID cố định và unique key nên chạy lại sẽ báo trùng, không ghi đè. Nếu thất bại giữa chừng, `ON_ERROR_STOP` dừng và connection đóng sẽ hủy transaction chưa commit. Không thêm `ON CONFLICT DO NOTHING` để che xung đột nội dung; kiểm tra batch đã commit và manifest trước khi retry.

### 5.2. Kiểm tra dữ liệu và chấm thử qua API

Chạy SELECT trong cùng database:

```sql
SELECT l.id, l.title, l.area, l.english_level, l.published,
       lq.position, q.id AS question_version_id, q.approved,
       q.question_key, q.revision, q.knowledge_key
FROM learning_lesson l
JOIN learning_lesson_question lq ON lq.lesson_id = l.id
JOIN learning_question_version q ON q.id = lq.question_version_id
WHERE l.id IN ('20000000-0000-0000-0000-000000000001',
               '20000000-0000-0000-0000-000000000002')
ORDER BY l.id, lq.position;
```

Kỳ vọng hai dòng, `position=0`, `published=true`, `approved=true`. Sau đó dùng [Swagger UI](SWAGGER-UI.md), [hướng dẫn Bearer JWT](AUTHENTICATION.md) và tài khoản local đã chọn cấp độ:

1. `GET /api/learning/lessons?area=VOCABULARY&level=B2`: thấy bài “Cụm từ ra quyết định”. Tham số `level` tường minh tránh bỏ sót vì mặc định tài khoản khác B2.
2. `POST /api/learning/lessons/20000000-0000-0000-0000-000000000001/attempts` với `{"requestId":"<UUID mới>"}`. Nhận `id` của attempt và câu hiện tại; **không được có `rules`/đáp án riêng trong prompt trả về**.
3. `POST /api/learning/attempts/{id}/questions/1/submissions` với `{"requestId":"<UUID mới khác>","answer":{"text":"make"}}`. Kỳ vọng `correct=true`, nhận giải thích tiếng Việt, progress hoàn tất.
4. `GET /api/learning/attempts/{id}/result`: xem kết quả. Có thể tạo attempt khác và trả lời sai để kiểm tra luồng ôn tập bằng API; không tự INSERT `review_item`.

DB `position=0` tương ứng API **`questions/1`**. Hệ thống chưa có API admin để tạo/import từ vựng; các POST learning hiện có dành cho lượt học và nộp đáp án. HTTP 409 `CONTENT_UNAVAILABLE` thường cần kiểm tra approval, JSON, cấp độ/khu học và danh sách câu; HTTP 409 `LEVEL_REQUIRED` yêu cầu chọn cấp độ tài khoản trước.

### 5.3. Đưa dữ liệu tự biên soạn vào ba bảng

Tạo một file SQL mới **ngoài** `src/main/resources/db/migration`, dựa trên mẫu đã thử. Mỗi batch cần manifest UUID/key và nguồn. Thứ tự INSERT:

```sql
BEGIN;
-- 1. learning_question_version: UUID mới, question_key/revision duy nhất,
--    knowledge_key ổn định theo nghĩa, area/level, approved, definition_json.
-- 2. learning_lesson: UUID mới, tiêu đề/mục tiêu/topic/area/level,
--    published = FALSE cho nội dung chưa sẵn sàng đưa vào catalog.
-- 3. learning_lesson_question: lesson_id, position 0..N-1, question_version_id.
COMMIT;
```

Đoạn trên mô tả thứ tự; SQL đầy đủ có thể chạy nằm trong [file mẫu](../examples/learning-content.sql). Với importer sau này, dùng JDBC prepared statement/JSON serializer, không ghép chuỗi từ nội dung crawl thành SQL. Nếu biên soạn SQL thủ công, escape dấu nháy đơn thành `''` và kiểm tra JSON riêng. Giới hạn `definition_json` hiện được codec kiểm tra là **65.536 ký tự Java**, không phải cột JSONB hoặc giới hạn byte ở DB.

Ánh xạ dữ liệu:

| Dữ liệu chuẩn hóa | Đích hiện có |
|---|---|
| Nghĩa/cụm cần học, ví dụ `make-a-decision` | `knowledge_key`, ví dụ `collocation.make-a-decision`; title Việt ở `knowledge_title`. Không chỉ dùng `make` nếu cần phân biệt kiến thức. |
| Một dạng bài kiểm tra kiến thức ấy | `question_key`, ví dụ `vocab.make-a-decision.fill-gap`; nhiều dạng bài có thể dùng cùng knowledge key. |
| Lần xuất bản câu hỏi | UUID mới + `revision` tăng trong cùng question key. |
| Nội dung hướng dẫn/ngữ cảnh | `definition_json.prompt`; giữ đáp án ngoài prompt khi cần kiểm tra đáp án đó. |
| Đáp án chính xác | `definition_json.rules.acceptedText` với TEXT_INPUT; xét các đáp án tương đương thực sự phù hợp ngữ cảnh. |
| Nghĩa Việt/giải thích/ví dụ | `knowledge_title`, `definition_json.explanation` và `example` theo mục đích bài. |
| Chủ đề/cấp độ đã duyệt | `learning_lesson.topic_key/topic_title`, `english_level`; câu hỏi phải cùng level/area. |
| IPA, nhiều nghĩa/bản dịch, license, source revision | Giữ trong hồ sơ trung gian/manifest; model hiện tại không có trường chuyên biệt cho những dữ liệu này. |

`knowledge_key` ảnh hưởng gom lịch ôn và chọn kiến thức mới cho Telegram; không gộp hai nghĩa khác nhau vào cùng khóa. Quy tắc này được dùng ở [QuestionBank](../src/main/java/com/learningenglish/learning/QuestionBank.java) và unique `(account_id, knowledge_key)` của review.

**Duyệt trước khi cho ứng dụng sử dụng:** giữ dữ liệu chưa duyệt ở staging. Nếu lưu draft vào DB, dùng `approved=false`, bài `published=false`; codec sẽ từ chối draft. Khi đã duyệt, tạo **phiên bản mới** `approved=true` và JSON đã kiểm tra, thay tham chiếu bài rồi publish trong transaction có kế hoạch. Không sửa trực tiếp draft row thành approved theo thói quen nếu muốn giữ nguyên nguyên tắc phiên bản bất biến của project.

`published=false` chỉ ẩn bài khỏi catalog. Câu `approved=true` vẫn có thể được QuestionBank chọn cho match/Telegram, nên đây **không phải cơ chế cách ly đầy đủ** để thử câu chưa được duyệt trên DB đang phục vụ người dùng. Hãy kiểm tra nội dung đã duyệt ở DB scratch trước.

### 5.4. Sửa nội dung và nhập nhiều lần

Không UPDATE/DELETE nội dung của `learning_question_version` đã được tham chiếu. Muốn sửa đáp án/giải thích, tạo UUID mới, tăng `revision`, giữ knowledge key nếu vẫn cùng kiến thức rồi chuyển tham chiếu hiện tại của bài trong transaction. Lượt học cũ, phiên ôn, phòng đấu và delivery Telegram đã giao phải giữ UUID cũ. Thuộc tính JPA `updatable=false` không chặn người vận hành UPDATE bằng SQL; đây là quy tắc phải giữ khi nhập thủ công.

Khi chạy lại batch, dùng manifest để phân biệt bản ghi đã có giống hệt với xung đột cùng key/revision nhưng khác nội dung. Dừng và báo xung đột; không `TRUNCATE`, upsert ghi đè hay sửa lịch sử người học. Với batch lớn, chia transaction có kích thước thử nghiệm và lưu trạng thái batch đã commit để retry từ điểm dừng.

Revision mới **không đồng nghĩa** phiên bản cũ bị loại khỏi mọi bộ chọn: QuestionBank vẫn xét các bản được duyệt, và một số luồng chọn biến thể theo knowledge key. Nếu cần thu hồi một câu sai khỏi mọi lần chọn mới, cần thiết kế cơ chế retirement riêng, vẫn giữ khả năng đọc/chấm phiên bản đã giao. Không tự đổi approval/xóa row cũ để xử lý việc này.

Các bước ở đây không tự cấp quyền chạy trên production. Trước một lần nhập production cần batch đã duyệt, kiểm chứng local/test, sao lưu, phương án khôi phục và phê duyệt thao tác dữ liệu theo quy định repository.

## 6. Nếu muốn có từ điển tra cứu đầy đủ

Đề xuất cho giai đoạn sau, **chưa tồn tại trong database và chưa có migration**:

| Thực thể đề xuất | Nội dung |
|---|---|
| `dictionary_entry` | Ngôn ngữ, headword gốc/khóa chuẩn hóa; từ loại có thể tách theo lexical entry. |
| `dictionary_sense` | Nghĩa thuộc entry, định nghĩa, nhãn/chuyên ngành, source sense ID. |
| `dictionary_translation` | Sense, ngôn ngữ đích, nghĩa dịch, nguồn/human/machine, trạng thái duyệt. |
| `dictionary_example`, `dictionary_pronunciation` | Ví dụ theo nghĩa; IPA/audio theo accent, nguồn và license từng tài sản. |
| `dictionary_source`, `dictionary_import_batch` | URL, revision/dump, checksum, giấy phép/ghi công, trạng thái batch. |
| Liên kết sense → kiến thức/câu hỏi | Truy vết từ dữ liệu nguồn tới `knowledge_key` và phiên bản câu hỏi; bài đã giao tiếp tục giữ snapshot/version cũ. |

Tách kho từ điển và kho bài tập cho phép một nghĩa có nhiều ví dụ/câu hỏi, nhiều bản dịch và nhiều nguồn. Không thêm các trường tùy ý vào `definition_json` như thể đó là contract hiện có. Mọi schema/API mới, tính năng retire và importer tự động cần được thiết kế, duyệt và kiểm thử riêng; chưa cần làm để nạp ví dụ học từ vựng bằng cấu trúc hiện tại.

## 7. Phạm vi đã kiểm chứng

Đã đối chiếu migration, entity, codec, service, controller và SQL mẫu với source; đã kiểm tra các trang nguồn chính thức nêu trong tài liệu. Kết quả thực thi các kiểm tra hiện có được ghi tại [VOCABULARY-DATA-001/RESULT](../.ai/tasks/VOCABULARY-DATA-001/RESULT.md).

Chưa tải toàn bộ dump, chưa đo độ phủ Anh–Việt, chưa gọi dịch có phí/tự host, chưa nhập PostgreSQL thực tế hoặc production. Các ví dụ mô tả hợp đồng kỹ thuật; chất lượng sư phạm, CEFR, giấy phép từng nội dung/media và khả năng phát âm thực tế vẫn cần người phụ trách xác nhận.
