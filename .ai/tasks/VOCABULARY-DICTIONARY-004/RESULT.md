# VOCABULARY-DICTIONARY-004: kết quả

24/12/2026. Mã đã commit ở nhánh `vocabulary-dictionary-004` (BE và FE). Dữ liệu đã nạp vào database trên máy này và trên VM (V17 → V18). Không thêm thư viện. VM chạy bản `20261224-2` từ 24/12/2026: 10 tài khoản, 12 bài nộp, 1 liên kết Telegram giữ nguyên; 5.177 bài học đang hiện. Cách deploy: `DEPLOY-VM.md` ở thư mục cha.

## Đã có trong database

| Dữ liệu | Số lượng |
|---|---|
| Nghĩa từ vựng nạp mới | 49.558 (Oxford 45.328, thành ngữ 1.762, kết hợp từ 2.468), đều có nghĩa Việt |
| Cây chủ đề | 18 nhóm, 77 chủ đề, 480 danh mục, 6 chủ điểm; 33.363 liên kết nghĩa và chủ đề |
| Bài từ vựng mới | 4.190 bài, đủ 480/480 danh mục |
| Bài thành ngữ mới | 378 bài, 55 chủ đề |
| Bài kết hợp từ mới | 333 bài, 28 nhóm |

Tài khoản, 16 lượt làm bài và 276 bài ngoài từ vựng giống hệt trước khi nạp.

## Đã làm

- `GET /api/dictionary/search`, `GET /api/dictionary/entries/{id}`; `GET /api/learning/vocabulary/topics`, `.../lessons`.
- Dạng câu `MATCHING` (nối từ với nghĩa), chỉ dùng trên web, không vào trận đấu và Telegram.
- Telegram `/dict <từ>`: tối đa 20 nút, bấm để xem nghĩa.
- `QuestionBank` lấy id trước rồi mới đọc câu hỏi, vì kho câu tăng từ vài nghìn lên khoảng 50.000.
- Dựng lại dữ liệu: `scripts/prepare_vocabulary_import.py`, `scripts/build_vocabulary_pack.py`; nạp: `Import-VocabularyV1.ps1 -Migrate`, `Import-LessonPack.ps1 -HideMissing`.

## Kiểm tra

- Backend: 115 unit test, 217 IT đạt. Sau đó sửa thêm chuẩn hóa Unicode ở tìm bài và vài điểm trong script; đã chạy lại unit test và 3 lớp IT liên quan. Frontend: 154 test đạt.
- Ba lượt duyệt của các agent không viết code: V18 (hai lần), toàn bộ tính năng, các chỗ sửa. Lượt cuối: chấp thuận.
- Tra cứu trên bản sao có đủ dữ liệu: 26 đến 273 ms.

## Chưa làm, đã biết

- Chưa thử `/dict` với bot thật; chưa thử trang soạn câu của admin trong trình duyệt sau khi sửa.
- 11.870 nghĩa Oxford không có cấp độ trong nguồn, để trống. Bài học chỉ có B1 đến C2, nên từ A1/A2 và từ không có cấp độ nằm ở bài B1.
- Nghĩa Việt do máy dịch, mới đọc ngẫu nhiên; 1.070 thành ngữ do AI xếp chủ đề, 337 thành ngữ ở nhóm thông dụng.
- Tra cứu chưa sửa lỗi chính tả ("recieve") và chưa nhận dạng biến thể ("went").
- 39 câu điền từ có từ đồng nghĩa cùng chữ cái đầu và cùng độ dài nhưng bị tính sai (illegal/illicit).
- Có vài mục gần trùng ("piece of cake", "a piece of cake"). Khoảng 30 chủ đề cũ cùng tên "C1 Mixed Vocabulary" nằm ở nhóm bài tổng hợp.
- `authoring_event(draft_id)` chưa có chỉ mục, để cho migration sau.
- Nguồn Oxford là `UNVERIFIED`: chủ dự án đã yêu cầu đưa lên VM công khai ngày 24/12/2026; quyền sử dụng vẫn chưa được xác minh.

## Quay lại

Bản sao lưu trước V18: `%USERPROFILE%\learning-english-backups\before-v18-20261224-133636.dump`. Trên VM: `/var/backups/learning-english/20261224-2-before.dump`, làm theo mục "Quay lại bản cũ" trong `DEPLOY-VM.md`.
