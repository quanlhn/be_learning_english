# Quy định file CSV từ vựng (định dạng v1)

Cập nhật 22/12/2026. Tài liệu này quy định **một cấu trúc CSV duy nhất** cho mọi dữ liệu từ vựng cào từ web hoặc biên soạn tay: từ đơn, cụm động từ, collocation, thành ngữ, cụm từ cố định, tục ngữ. Áp dụng cho cả mục có nghĩa tiếng Việt và mục chỉ có giải thích tiếng Anh.

Ba file cũ `english_b1.csv`, `english_b2.csv`, `english_c1.csv` **không** theo định dạng này. Chúng vẫn được nhập bằng các adapter riêng mô tả trong [Nhập kho từ vựng](VOCABULARY-IMPORT.md). Dữ liệu mới phải theo định dạng v1 dưới đây.

> **Trạng thái:** đây là quy định định dạng. Importer hiện tại chưa đọc được định dạng v1, và schema còn thiếu một số cột. Xem [Ánh xạ vào database](#ánh-xạ-vào-database-và-phần-chưa-hỗ-trợ).

## 1. Quy tắc chung

| Quy tắc | Yêu cầu |
|---|---|
| Mã hóa | UTF-8, có hoặc không có BOM. Chuỗi tiếng Việt ở dạng Unicode NFC. |
| Dòng đầu | **Bắt buộc có header**, đúng tên và đúng thứ tự 22 cột ở [mục 2](#2-danh-sách-cột). |
| Phân cách cột | Dấu phẩy `,`. |
| Bọc ô | **Bọc mọi ô trong ngoặc kép**, kể cả ô trống (`""`). Dấu `"` trong nội dung viết thành `""`. |
| Xuống dòng | Kết thúc dòng bằng LF hoặc CRLF. **Không được có ký tự xuống dòng trong ô.** |
| Một dòng | **Mỗi dòng là một nghĩa.** Từ có 3 nghĩa thì viết 3 dòng với cùng `headword`. |
| Ô trống | Để trống `""`. Không viết `N/A`, `-`, `null`, `none`. |
| Nhiều giá trị | Ngăn bằng `\|`, không có khoảng trắng hai bên: `formal\|written`. Bản thân giá trị không được chứa `\|`. |
| Khoảng trắng | Bỏ khoảng trắng đầu và cuối ô. Gộp nhiều khoảng trắng liền nhau thành một. |
| Nguồn | **Mỗi file chỉ lấy từ một nguồn**: `source_key` giống nhau trên mọi dòng. |
| Khóa duy nhất | Trong một file, bộ `(headword, entry_type, part_of_speech, sense_no)` không được lặp lại. |

Đặt tên file theo mẫu `vocab-v1__<source_key>__<yyyy-mm-dd>.csv`, ví dụ `vocab-v1__site-a__2026-12-22.csv`.

## 2. Danh sách cột

Header đầy đủ, copy nguyên dòng:

```csv
"headword","entry_type","base_word","part_of_speech","sense_no","ipa_uk","ipa_us","meaning_vi","definition_en","example_en","example_vi","pattern","usage_labels","synonyms","antonyms","english_level","topic","meaning_vi_origin","source_key","source_url","license_code","scraped_at"
```

| # | Cột | Bắt buộc | Nhiều giá trị | Tóm tắt |
|---|---|---|---|---|
| 1 | `headword` | ✅ | | Mục từ hoặc cụm từ tiếng Anh |
| 2 | `entry_type` | ✅ | | Loại mục ([mục 3](#3-giá-trị-cho-phép)) |
| 3 | `base_word` | | | Từ gốc của cụm |
| 4 | `part_of_speech` | ✅ | | Từ loại, hoặc chức năng ngữ pháp của cụm |
| 5 | `sense_no` | ✅ | | Số thứ tự nghĩa, bắt đầu từ `1` |
| 6 | `ipa_uk` | | | Phiên âm giọng Anh |
| 7 | `ipa_us` | | | Phiên âm giọng Mỹ |
| 8 | `meaning_vi` | ✅* | | Nghĩa tiếng Việt |
| 9 | `definition_en` | ✅* | | Giải thích bằng tiếng Anh |
| 10 | `example_en` | | | Một câu ví dụ tiếng Anh |
| 11 | `example_vi` | | | Bản dịch câu ví dụ |
| 12 | `pattern` | | ✅ | Cấu trúc dùng |
| 13 | `usage_labels` | | ✅ | Nhãn văn phong hoặc vùng miền |
| 14 | `synonyms` | | ✅ | Từ đồng nghĩa |
| 15 | `antonyms` | | ✅ | Từ trái nghĩa |
| 16 | `english_level` | khuyến nghị | | `B1` · `B2` · `C1` · `C2` |
| 17 | `topic` | khuyến nghị | ✅ | Chủ đề, viết bằng tiếng Việt |
| 18 | `meaning_vi_origin` | khi có `meaning_vi` | | Nguồn gốc của nghĩa tiếng Việt |
| 19 | `source_key` | ✅ | | Mã nguồn, giống nhau trong cả file |
| 20 | `source_url` | | | URL trang chứa mục từ đó |
| 21 | `license_code` | ✅ | | Mã giấy phép của nguồn |
| 22 | `scraped_at` | | | Thời điểm cào |

\* **Mỗi dòng cần ít nhất một trong hai cột `meaning_vi` hoặc `definition_en`.** Có cả hai thì càng tốt.

### Chi tiết từng cột

**`headword`** (tối đa 500 ký tự)
- Giữ nguyên chữ hoa/thường như nguồn: `Polish` (người Ba Lan) khác `polish` (đánh bóng).
- **Không** ghi từ loại trong mục từ: viết `amenities`, không viết `amenities (n)`.
- **Không** gộp nhiều mục bằng `/` hoặc `,`: `dark/light/pale` phải tách thành 3 dòng.
- **Không** dùng ngoặc đơn trong mục từ. Phần tùy chọn hoặc biến thể đưa vào `pattern`: ghi `cool as a cucumber`, còn `(as) cool as a cucumber` thì đưa vào `pattern`.
- Thống nhất cách viết chỗ trống: `sb`, `sth`, `one's`, `oneself`, `sb's`. Ví dụ: `make up one's mind`.
- Với cụm động từ, mục từ **không** có tân ngữ: ghi `run out of`, còn `run out of sth` đưa vào `pattern`.

**`base_word`**: từ trung tâm, để nhóm các cụm quanh một từ. Ví dụ `run out of` → `run`, `make a decision` → `decision`, `heavy rain` → `rain`. Để trống với `word`.

**`part_of_speech`** (tối đa 80 ký tự): chỉ một giá trị trong [danh sách](#part_of_speech). Với cụm từ, ghi **chức năng ngữ pháp** của cả cụm: `break the ice` → `verb`, `heavy rain` → `noun`, `by the way` → `adverb`. Không xác định được thì ghi `unknown`; không tự đoán.

**`sense_no`**: thứ tự nghĩa theo nguồn, là số nguyên dương, đánh số riêng cho từng `(headword, entry_type, part_of_speech)`. Ví dụ: `bank`/`noun` có nghĩa 1 và 2; `bank`/`verb` lại bắt đầu từ 1.

**`ipa_uk`, `ipa_us`**: viết trong dấu gạch chéo: `/bæŋk/`. Lấy đúng từ nguồn, **không tự tạo phiên âm**. Nguồn chỉ có một phiên âm không rõ giọng thì điền vào `ipa_uk`, để trống `ipa_us`.

**`meaning_vi`**
- Chỉ ghi **một nghĩa**. Các từ gần nghĩa của cùng một nghĩa được ngăn bằng `, `: `hết, cạn`.
- Không gộp hai nghĩa khác nhau bằng `;` hoặc `/`. Nghĩa khác thì viết dòng khác.
- Không ghi từ loại ở đầu (`(n) ngân hàng`). Nên tránh ngoặc đơn và `/`, và nên dài **dưới 250 ký tự**, vì bộ tạo câu hỏi bỏ qua nghĩa vi phạm các điều kiện này ([VocabularyLessonGenerator.java:104](../src/main/java/com/learningenglish/vocabulary/VocabularyLessonGenerator.java#L104)).

**`definition_en`**: giải thích bằng tiếng Anh cho đúng nghĩa ở dòng đó. Giữ nguyên văn phong của nguồn.

**`example_en`, `example_vi`**: mỗi dòng **một** câu ví dụ, ví dụ phải minh họa đúng nghĩa ở dòng đó. Chỉ điền `example_vi` khi có `example_en`.

**`pattern`**: cấu trúc dùng, biến thể, giới từ đi kèm. Ví dụ: `run out of sth`; `turn sth off|turn off sth`; `make a decision (about/on sth)`. Trong cột này được dùng ngoặc đơn và `/`.

**`english_level`**: chỉ nhận `B1`, `B2`, `C1`, `C2`. Nguồn ghi A1/A2 hoặc không có cấp độ thì để trống; không quy đổi.

**`topic`** (mỗi chủ đề tối đa 200 ký tự): tên chủ đề bằng tiếng Việt. **Ưu tiên dùng lại tên chủ đề đã có trong DB** (`SELECT title FROM vocabulary_topic ORDER BY title`). Tên chủ đề được chứa dấu phẩy, vì ô luôn được bọc ngoặc kép, nhưng không được chứa `|`.

**`meaning_vi_origin`**: bắt buộc khi có `meaning_vi`, phải để trống khi `meaning_vi` trống.
- `source`: lấy nguyên văn từ nguồn.
- `manual`: người biên soạn tự viết hoặc sửa.
- `machine`: dịch máy hoặc AI tạo, **cần người duyệt** trước khi dùng.

**`source_key`** (tối đa 160 ký tự): chỉ gồm `a-z`, `0-9`, `-`. Ví dụ `site-a`, `manual-2026-12`. Giống nhau trên mọi dòng của file.

**`source_url`**: URL tuyệt đối `http(s)://` của trang chứa mục từ.

**`license_code`** (tối đa 80 ký tự): ví dụ `CC-BY-SA-4.0`, `CC-BY-4.0`, `PUBLIC-DOMAIN`, `PERMISSION-GRANTED`. **Chưa kiểm tra điều khoản sử dụng của nguồn thì ghi `UNVERIFIED`.** Dữ liệu `UNVERIFIED` chỉ dùng nội bộ, chưa được xuất bản cho người học.

**`scraped_at`**: ISO 8601, dạng ngày `2026-12-22` hoặc thời điểm UTC `2026-12-22T08:30:00Z`.

## 3. Giá trị cho phép

Viết thường, đúng chính tả như bảng. Giá trị ngoài danh sách sẽ bị từ chối.

### `entry_type`

| Giá trị | Dùng cho | Ví dụ | `part_of_speech` thường gặp |
|---|---|---|---|
| `word` | Từ đơn, từ ghép mà từ điển coi là một mục từ | `bank`, `well-known`, `ice cream` | Từ loại thật |
| `phrasal_verb` | Động từ + tiểu từ/giới từ | `give up`, `run out of`, `look forward to` | `verb` |
| `collocation` | Từ hay đi cùng nhau, nghĩa suy ra được từ từng từ | `heavy rain`, `make a decision`, `strong coffee` | Chức năng của cụm |
| `idiom` | Thành ngữ, nghĩa bóng, không suy ra được từ từng từ | `break the ice`, `a piece of cake` | Chức năng của cụm |
| `phrase` | Cụm cố định khác: cụm giới từ, từ nối, câu giao tiếp | `in charge of`, `by the way`, `as a matter of fact` | Chức năng của cụm |
| `proverb` | Tục ngữ, châm ngôn là câu hoàn chỉnh | `Actions speak louder than words.` | `unknown` |

Khó phân biệt giữa `collocation` và `idiom` thì hỏi: *người học có đoán được nghĩa khi biết nghĩa từng từ không?* Đoán được là `collocation`, không đoán được là `idiom`.

### `part_of_speech`

`noun` · `verb` · `adjective` · `adverb` · `preposition` · `conjunction` · `pronoun` · `determiner` · `interjection` · `unknown`

Quy đổi từ nhãn của nguồn: `n` → `noun`, `v` → `verb`, `adj` → `adjective`, `adv` → `adverb`, `prep` → `preposition`, `conj` → `conjunction`, `pron` → `pronoun`, `det` → `determiner`, `exclam`/`int` → `interjection`. Nguồn ghi một nghĩa thuộc hai từ loại (`n & v`) thì tách thành hai dòng, mỗi dòng một nghĩa đúng của từ loại đó.

### `usage_labels`

`formal` · `informal` · `slang` · `offensive` · `literary` · `old-fashioned` · `humorous` · `written` · `spoken` · `technical` · `uk` · `us`

### `english_level`

`B1` · `B2` · `C1` · `C2` · trống

### `meaning_vi_origin`

`source` · `manual` · `machine` · trống (chỉ khi `meaning_vi` trống)

## 4. Ví dụ đầy đủ

```csv
"headword","entry_type","base_word","part_of_speech","sense_no","ipa_uk","ipa_us","meaning_vi","definition_en","example_en","example_vi","pattern","usage_labels","synonyms","antonyms","english_level","topic","meaning_vi_origin","source_key","source_url","license_code","scraped_at"
"bank","word","","noun","1","/bæŋk/","/bæŋk/","ngân hàng","an organization where people can keep or borrow money","I need to go to the bank.","Tôi cần ra ngân hàng.","","","","","B1","Tài chính","source","site-a","https://example.com/bank","UNVERIFIED","2026-12-22"
"bank","word","","noun","2","/bæŋk/","/bæŋk/","bờ sông","the land along the side of a river","We sat on the river bank.","Chúng tôi ngồi trên bờ sông.","","","","","B2","Thiên nhiên","source","site-a","https://example.com/bank","UNVERIFIED","2026-12-22"
"resilient","word","","adjective","1","/rɪˈzɪl.i.ənt/","/rɪˈzɪl.jənt/","","able to recover quickly after difficult situations","Children are often very resilient.","","","","tough|adaptable","fragile","C1","","","site-a","https://example.com/resilient","UNVERIFIED","2026-12-22"
"run out of","phrasal_verb","run","verb","1","","","hết, cạn","to use all of something so that none is left","We've run out of milk.","Chúng ta hết sữa rồi.","run out of sth","","","","B1","","source","site-a","https://example.com/run-out-of","UNVERIFIED","2026-12-22"
"turn off","phrasal_verb","turn","verb","1","","","tắt (thiết bị)","to stop a machine or light from working","Please turn off the lights.","Vui lòng tắt đèn.","turn sth off|turn off sth","","switch off","turn on","B1","","machine","site-a","https://example.com/turn-off","UNVERIFIED","2026-12-22"
"make a decision","collocation","decision","verb","1","","","đưa ra quyết định","to choose what to do after thinking about it","","","make a decision (about/on sth)","","decide","","B1","Công việc","manual","site-a","https://example.com/decision","UNVERIFIED","2026-12-22"
"break the ice","idiom","","verb","1","","","phá vỡ sự ngại ngùng ban đầu","to make people feel more relaxed when they first meet","A joke can help break the ice.","Một câu đùa có thể giúp phá vỡ sự ngại ngùng.","","informal","","","B2","Giao tiếp","source","site-a","https://example.com/break-the-ice","UNVERIFIED","2026-12-22"
"cool as a cucumber","idiom","","adjective","1","","","bình tĩnh, điềm tĩnh","very calm, especially in a difficult situation","","","(as) cool as a cucumber","informal","","","C1","","source","site-a","https://example.com/cool-as-a-cucumber","UNVERIFIED","2026-12-22"
"by the way","phrase","","adverb","1","","","nhân tiện","used to introduce a new topic in a conversation","By the way, have you seen Tom?","Nhân tiện, bạn có gặp Tom không?","","spoken","","","B1","Giao tiếp","source","site-a","https://example.com/by-the-way","UNVERIFIED","2026-12-22"
```

## 5. Cách ghi file trong scraper

Python, dùng thư viện chuẩn:

```python
import csv, unicodedata

COLUMNS = ["headword", "entry_type", "base_word", "part_of_speech", "sense_no",
           "ipa_uk", "ipa_us", "meaning_vi", "definition_en", "example_en", "example_vi",
           "pattern", "usage_labels", "synonyms", "antonyms", "english_level", "topic",
           "meaning_vi_origin", "source_key", "source_url", "license_code", "scraped_at"]

def clean(value) -> str:
    if value is None:
        return ""
    if isinstance(value, (list, tuple)):          # cột nhiều giá trị
        value = "|".join(clean(v) for v in value if clean(v))
    text = unicodedata.normalize("NFC", str(value))
    return " ".join(text.split())                 # bỏ xuống dòng, gộp khoảng trắng

with open("vocab-v1__site-a__2026-12-22.csv", "w", encoding="utf-8", newline="") as f:
    writer = csv.DictWriter(f, fieldnames=COLUMNS, quoting=csv.QUOTE_ALL)
    writer.writeheader()
    for row in rows:                              # rows: list[dict] do scraper tạo
        writer.writerow({c: clean(row.get(c)) for c in COLUMNS})
```

Khi sửa file bằng Excel, chọn **Save As → CSV UTF-8**. Excel có thể bỏ ngoặc kép ở các ô không cần; như vậy vẫn đọc được, nhưng nên chạy lại script trên để chuẩn hóa trước khi nộp.

Nên lưu riêng dữ liệu gốc (HTML/JSON) mỗi lần cào. Coi file CSV là bản đã làm sạch, có thể tạo lại từ dữ liệu gốc.

## 6. Danh sách kiểm tra trước khi nhập

- [ ] UTF-8 hợp lệ, header đúng 22 cột, đúng thứ tự.
- [ ] Mọi dòng có đủ 22 ô. Không có ô nào chứa ký tự xuống dòng.
- [ ] `headword`, `entry_type`, `part_of_speech`, `sense_no`, `source_key`, `license_code` đều có giá trị.
- [ ] Mỗi dòng có `meaning_vi` hoặc `definition_en`.
- [ ] `entry_type`, `part_of_speech`, `usage_labels`, `english_level`, `meaning_vi_origin` chỉ dùng giá trị trong [mục 3](#3-giá-trị-cho-phép).
- [ ] `meaning_vi_origin` có giá trị khi và chỉ khi `meaning_vi` có giá trị.
- [ ] `headword` không chứa `(`, `)`, `/` và không có nhãn từ loại.
- [ ] `sense_no` là số nguyên dương. Không trùng khóa `(headword, entry_type, part_of_speech, sense_no)`.
- [ ] `source_key` giống nhau trên cả file và đúng mẫu `[a-z0-9-]+`.
- [ ] Độ dài không vượt giới hạn: `headword` ≤ 500, `part_of_speech` ≤ 80, mỗi `topic` ≤ 200, `source_key` ≤ 160, `license_code` ≤ 80.

## Ánh xạ vào database và phần chưa hỗ trợ

| Cột CSV | Bảng/cột ([V9](../src/main/resources/db/migration/V9__create_vocabulary_catalog.sql)) | Hiện trạng |
|---|---|---|
| `headword` | `vocabulary_entry.headword` | Có |
| `part_of_speech` | `vocabulary_sense.part_of_speech` | Có |
| `meaning_vi` | `vocabulary_sense.meaning_vi` | Có, nhưng đang `NOT NULL` |
| `ipa_uk`, `ipa_us` | `vocabulary_pronunciation.ipa` | Có, nhưng chưa lưu giọng (accent) |
| `english_level`, `topic` | `vocabulary_sense_context`, `vocabulary_topic` | Có, nhưng cả hai đang bắt buộc để tạo context |
| `source_key`, `source_url`, `license_code` | `vocabulary_source` | Có |
| Toàn bộ dòng gốc | `vocabulary_import_record.raw_fields_json` | Có, giữ nguyên để truy vết |
| `entry_type`, `base_word`, `definition_en`, `example_*`, `pattern`, `usage_labels`, `synonyms`, `antonyms`, `meaning_vi_origin`, `sense_no` | — | **Chưa có cột**; tạm thời chỉ còn lại trong `raw_fields_json` |

Để nhập đầy đủ định dạng v1 còn cần:

1. **Migration mới** cho các thay đổi sau:
   - cho `meaning_vi` được trống, thêm `definition_en` và điều kiện `CHECK (meaning_vi IS NOT NULL OR definition_en IS NOT NULL)`;
   - thêm `entry_type`/`base_word`;
   - thêm bảng câu ví dụ;
   - thêm cột accent cho phát âm;
   - thêm nơi lưu nhãn văn phong và từ đồng/trái nghĩa.
2. **Quyết định cách xử lý dòng thiếu `english_level`/`topic`**: hiện `vocabulary_sense_context` bắt buộc cả hai.
3. **Adapter v1 trong [VocabularyCsvNormalizer](../src/main/java/com/learningenglish/vocabulary/VocabularyCsvNormalizer.java)**, nhận diện file v1 bằng header. Hiện importer từ chối mọi định dạng lạ.
4. **Bộ tạo câu hỏi**: dòng chỉ có `definition_en` sẽ chưa vào bài học cho đến khi có `meaning_vi`, hoặc khi có thêm dạng câu hỏi theo định nghĩa tiếng Anh.
