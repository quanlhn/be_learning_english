# VOCABULARY-DICTIONARY-004: kho từ điển, bài học theo chủ đề, tra cứu web và Telegram

Lập ngày 24/12/2026. Yêu cầu của chủ dự án:

1. Nạp hết từ vựng trong `dic-asset/out` vào database, giữ topic, category và level.
2. Mỗi category trong mỗi topic đều có bài học, không thiếu cái nào. Thêm bài cho idioms và collocations. Có thể đa dạng loại bài.
3. Trang Học, phần Từ vựng: tìm bài theo topic/category (hiện chỉ theo level).
4. Header có thêm "Tra cứu": ô tìm gọi API, debounce 200 ms, kết quả phù hợp nhất lên đầu, chọn từ thì hiện chi tiết. Tra được từ vựng và idioms.
5. Telegram: `/dict bar` hiện tối đa 20 nút theo thứ tự phù hợp, bấm nút thì hiện giải nghĩa.

## Dữ liệu

| File | Số dòng | Ghi chú |
|---|---|---|
| `vocab-v1__oxford-topics` | 45.328 nghĩa, 22.811 mục từ | 28.822 nghĩa có category. Nghĩa tiếng Việt đang được một agent khác dịch, chỉ lấy sau khi agent đó xong |
| `vocab-v1__idiom-lists` | 1.762 idiom | đủ nghĩa Việt; 355 có chủ đề, không có level |
| `vocab-v1__academic-collocation-list` | 2.468 collocation | đủ nghĩa Việt; không có chủ đề, level, ví dụ |
| `topic_map.csv` | 18 nhóm, 77 topic, 480 category | |

CSV để trống level của từ A1/A2 theo spec. Script dựng lại CSV từ cache với A1/A2 (không ghi gì vào `dic-asset`), nên database lưu đủ level A1 đến C2 có trong nguồn.

## Database: V18 (chỉ thêm)

[V18](../../../src/main/resources/db/migration/V18__extend_vocabulary_dictionary.sql)

- `vocabulary_topic`: thêm cây GROUP > TOPIC > CATEGORY.
- `vocabulary_sense`: thêm loại mục từ, định nghĩa, ví dụ, IPA Anh/Mỹ, cấu trúc, nhãn, đồng/trái nghĩa, level A1–C2, nguồn. `meaning_vi` được phép NULL cho nghĩa chưa dịch.
- `vocabulary_sense_topic`: một nghĩa thuộc nhiều category.
- `learning_lesson`: `lesson_kind`, topic cha, nhóm. Bài từ vựng cũ được gán kind theo `topic_key`.
- Hai chỉ mục cho `learning_question_version` (chọn theo kỹ năng + level, theo điểm kiến thức).
- Không xóa cột, bảng hay dòng nào. Bản server cũ vẫn chạy được khi V18 đã áp dụng, vì không đọc cột mới; chỉ `meaning_vi` NULL là khác, và truy vấn cũ sẽ được lọc trong bản mới.

## Backend

- `VocabularyV1ImportCommand`: đọc `topic_map.csv` và các CSV v1, kiểm tra trước, ghi trong một transaction, chạy lại không tạo trùng. Danh tính của nghĩa = nguồn + mục từ + loại + từ loại + định nghĩa (hoặc nghĩa Việt nếu không có định nghĩa); bản dịch được sửa thì cập nhật tại chỗ.
- `GET /api/dictionary/search?q&type&limit` (tối đa 20) và `GET /api/dictionary/entries/{id}`. Thứ tự: trùng hẳn, bắt đầu bằng, có từ đó bên trong, chứa chuỗi, rồi mới tới nghĩa tiếng Việt; cùng hạng thì level thấp và từ ngắn trước.
- `GET /api/learning/vocabulary/topics?kind&level` (cây nhóm > topic > category kèm tiến độ) và `GET /api/learning/vocabulary/lessons?kind&level&topic&category&q&page&size`. API cũ giữ nguyên.
- Dạng câu mới `MATCHING` (nối từ với nghĩa): `prompt.tiles` là từ, `prompt.options` là nghĩa, đáp án là `tileIds` chứa id nghĩa theo thứ tự các từ. Không dùng cho Telegram và trận đấu.
- `QuestionBank`: chọn câu cho trận đấu bằng cách lấy id trước rồi mới đọc nội dung, để không phải đọc cả chục nghìn câu.
- Telegram `/dict <từ>`: 20 nút `w:<id 22 ký tự>`, bấm thì gửi chi tiết. Chỉ tài khoản đã liên kết, như các lệnh khác.

## Bài học (gói `lesson-pack-v3`, dựng bằng script, nạp bằng importer có sẵn)

- WORD: mỗi category chia theo level, mỗi bài tối đa 8 từ. Từ A1/A2 hoặc không có level vào bài B1 (hệ thống bài chỉ có B1–C2). Nhóm dưới 4 từ gộp vào level liền kề trong cùng category.
- IDIOM: idiom của hai nguồn gom theo 77 topic; idiom chưa có chủ đề do Claude xếp loại (ghi rõ nguồn gốc). Bài không có level nguồn xếp ở C1.
- COLLOCATION: theo kiểu kết hợp (tính từ + danh từ...), rồi theo từ gốc.
- Dạng câu: nối từ và nghĩa, chọn nghĩa, chọn từ theo nghĩa, chọn từ theo định nghĩa, điền từ vào câu ví dụ, ghép chữ, chọn từ kết hợp.
- Trang bài học có thêm thẻ lật để học từ trước khi làm bài.

## Xong khi

- Số nghĩa trong database = số dòng CSV của từng nguồn; mọi nghĩa có category trong CSV có liên kết tương ứng; level khớp.
- 480/480 category có ít nhất một bài WORD đã đăng; mọi từ có category và có nghĩa Việt nằm trong ít nhất một bài của category đó.
- Mọi idiom và collocation có nghĩa Việt nằm trong ít nhất một bài.
- Mỗi câu tự chấm đúng với đáp án lưu; lựa chọn sai không trùng nghĩa với đáp án đúng.
- `mvnw verify` và test FE đạt; đã thử trên trình duyệt với dữ liệu thật; đã đo thời gian tìm kiếm.
- Một agent không viết code duyệt kế hoạch và V18 trước khi áp dụng, và duyệt kết quả cuối.

## Rủi ro

- Dữ liệu Oxford là `UNVERIFIED`: điều khoản của trang không cho lấy tự động, spec CSV nói không đăng cho người học. Dùng riêng trên máy thì tùy chủ dự án; đưa lên máy chủ công khai cần chủ dự án quyết định.
- Idiom chủ đề do Claude xếp, nghĩa Việt do máy dịch: chưa có người đọc lại.

## Duyệt

24/12/2026, agent duyệt độc lập (không viết code): **CHẤP THUẬN KÈM SỬA ĐỔI**, xem V18 bản có cột `assigned`.

Đã sửa theo yêu cầu: ràng buộc `ck_vocabulary_topic_tier`; chỉ mục `ix_authoring_question_key`; định danh nghĩa theo định nghĩa + số lần lặp (không có định nghĩa thì theo `sense_no`), không dùng nghĩa tiếng Việt; hash chủ đề theo `topic_key`; Oxford chỉ khớp CATEGORY, danh sách idiom khớp TOPIC, GROUP, CATEGORY rồi THEME; mọi chỗ ghi bài VOCABULARY đều ghi `lesson_kind`; `QuestionBank` chọn id trước ở cả ba hàm; MATCHING không lặp từ hoặc nghĩa; tra cứu của admin bỏ nghĩa rỗng. Chủ đề nguồn đặt luôn thắng chủ đề tự gán (`assigned=TRUE`).

Còn phải làm khi sinh bài: `topicKey` là slug `[a-z0-9-]`, bài IDIOM có tiền tố riêng (`food` đã là khóa của bài WORD). Bài cũ không có chủ đề cha nằm ở nhóm chung, tự là chủ đề của mình.

Thứ tự áp dụng: V18, server mới, rồi mới nạp từ điển và bài học. V18 đã sửa sau lần duyệt nên cần duyệt lại trước khi chạy trên database thật.

Lần duyệt 2 (24/12 13:10, agent mới): **V18 được áp dụng, không cần sửa SQL**. Phê duyệt chỉ cho file có md5 `1a2b7bcb9f1f2a9d1c199bb9dd68b623`. Agent này đã tự dựng V2–V17, nạp dữ liệu rồi chạy V18: dữ liệu cũ giữ nguyên, 0,9 giây. Điều kiện cho bước nạp:

1. Dịch xong rồi mới dựng gói cuối, không dùng `--partial`.
2. Nạp gói mới phải ẩn bài v3 cũ không còn trong gói: đã thêm `--hide-missing`.
3. Thứ tự: sao lưu, V18, server mới, từ vựng, bài học.
4. Cấp độ A1/A2 phải dựng lại được: đã lưu `oxford_low_levels.csv`.

Để lại cho migration sau: `authoring_event(draft_id)` chưa có chỉ mục (có từ trước V18), mỗi lần tra 45 ms trên 144.577 dòng.

Duyệt cuối toàn bộ (24/12 13:16, agent mới): **CHẤP THUẬN KÈM SỬA ĐỔI**. Đã sửa: câu trận đấu hết ngẫu nhiên ở nhóm ít câu; thứ tự từ loại theo cấp độ dễ nhất; tìm từ mới trên điện thoại khi đang mở một từ; khóa chủ đề `food` trùng bài cũ (nay là `topic-food`); nút Telegram của từ đã mất; tìm tiếng Việt không dấu; nút Quay lại; tiêu điểm bàn phím ở câu nối từ; trình soạn câu của admin; ký tự NUL; câu hỏi mập mờ trong gói bài. Chưa sửa: xem RESULT.

Duyệt các chỗ sửa (24/12 13:34, agent mới): **CHẤP THUẬN**, nạp được.

## Tiến độ (24/12 13:40)

- Đã xong và đã nạp dữ liệu thật. Xem [RESULT](RESULT.md).
