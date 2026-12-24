# Gói bài từ vựng v3

Bài học sinh từ kho `dic-asset`: mỗi category của mỗi topic có ít nhất một bài, thêm bài thành ngữ và kết hợp từ. Thư mục `lessons/` được sinh ra nên không lưu trong git.

Dựng lại từ thư mục `be_learning_english`:

```powershell
python scripts/prepare_vocabulary_import.py
python scripts/build_vocabulary_pack.py
./scripts/Import-VocabularyV1.ps1 -Migrate
./scripts/Import-LessonPack.ps1 -PackDirectory data/lesson-pack-v3 -HideMissing
```

1. Lệnh đầu gom CSV vào `data/vocabulary-v1` và điền nghĩa Việt từ `dic-asset/data/oxford_meanings_vi.csv`.
2. Lệnh thứ hai sinh bài và tự kiểm tra; thiếu category nào thì báo lỗi và dừng. Dùng `--partial` khi bản dịch chưa xong.
3. Hai lệnh cuối cần file jar mới (`mvn -DskipTests package`). Chạy lại không tạo trùng; `-HideMissing` ẩn các bài v3 cũ mà gói mới không còn. Sao lưu database trước khi chạy `Import-VocabularyV1.ps1`, vì script đó không tự sao lưu.

`data/vocabulary-v1/assigned_topics.csv` là chủ đề do AI xếp cho các thành ngữ mà nguồn không ghi chủ đề. Có thể sửa tay rồi dựng lại. `oxford_low_levels.csv` giữ cấp độ A1/A2 mà CSV gốc để trống.
