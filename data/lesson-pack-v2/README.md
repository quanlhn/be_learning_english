# Gói bài học v2

Gói này bổ sung cho v1: từ vựng theo chủ đề, kết hợp từ, thành ngữ, ngữ pháp C2 và các điểm ngữ pháp B1/B2 mà v1 chưa có. Danh sách từ trong `data/english_*.csv` và `dic-asset/out` chỉ dùng để chọn từ cần dạy; câu ví dụ, câu hỏi và lời giải thích do Claude viết.

**Ai đã đọc lại:** Claude (tác giả) đọc lại toàn bộ câu hỏi một lượt. Một phiên Claude khác rà độc lập và chỉ ra 27 câu quá giống trang nguồn, một số câu có hai đáp án và vài giải thích sai; các lỗi đó đã được sửa, phiên đó sau đó kiểm tra lại 64 mục đã sửa và không thấy lỗi mới. Chưa có giáo viên hay người bản ngữ nào duyệt gói này.

| Kỹ năng | B1 | B2 | C1 | C2 | Tổng |
|---|---|---|---|---|---|
| Từ vựng (chủ đề, kết hợp từ, thành ngữ) | 11 bài, 132 câu | 19 bài, 210 câu | 17 bài, 188 câu | 2 bài, 20 câu | 49 bài, 550 câu |
| Ngữ pháp | 5 bài, 50 câu | 5 bài, 50 câu | | 8 bài, 80 câu | 18 bài, 180 câu |
| Phát âm (trọng âm) | | | | 2 bài, 16 câu | 2 bài, 16 câu |
| Tổng | 16 bài, 182 câu | 24 bài, 260 câu | 17 bài, 188 câu | 12 bài, 116 câu | **69 bài, 746 câu** |

Mỗi bài từ vựng dạy 8 mục. Mỗi mục có ít nhất một câu hỏi và một `knowledgeKey` riêng, nên phần ôn tập nhắc lại đúng từ đã sai.

## Đưa vào ứng dụng

Chạy trong thư mục `be_learning_english`. Lệnh thứ hai ghi vào database thật và tự sao lưu trước khi ghi.

```powershell
./mvnw.cmd -DskipTests package
powershell -ExecutionPolicy Bypass -File scripts/Import-LessonPack.ps1 -PackDirectory data/lesson-pack-v2
```

**Không thêm `-HidePrevious`.** Tùy chọn đó ẩn mọi bài cũ không thuộc gói nào trong các kỹ năng có ở gói này, tức là ẩn cả bài từ vựng đã có sẵn trong ứng dụng.

## Dựng lại và kiểm tra

Chỉ cần dựng lại khi sửa file trong `source/`, hoặc sau khi clone vì file WAV không nằm trong git.

```powershell
python -I scripts/build_lesson_pack.py --assets C:/Users/Admin/Documents/Quan/projects/dic-asset --pack data/lesson-pack-v2
python -I scripts/check_lesson_pack.py --pack data/lesson-pack-v2
```

- Lệnh dựng xóa và tạo lại `lessons/`, `audio/`. Nó cũng ghi các từ đã dùng vào `dic-asset/used_sources.csv`. Lần dựng hiện tại dùng một bản sao của file đó, nên sổ gốc chưa có các từ của v2.
- Tên thư mục phải kết thúc bằng `-v2`, `-v3`…: từ v2 trở đi, đáp án được xáo vị trí ngay trong file và bài mới xếp sau bài của gói trước.
- Lệnh kiểm tra xem: định dạng; đáp án lưu có khớp với các lựa chọn và luật chấm không; câu hoặc điểm kiến thức trùng với v1; độ dài và vị trí của đáp án đúng; có lời giải thích; câu trong phần lý thuyết trùng với câu hỏi; câu giống trang nguồn từ 60% trở lên.
- Lệnh này **không** biết đáp án có đúng tiếng Anh hay không, cũng không biết câu có đáp án thứ hai. Việc đó phải có người đọc.
- Phần so với trang nguồn cần thư mục `dic-asset` (đổi bằng `--sources`). Không có thư mục đó thì script in `SKIPPED` và bỏ qua phần này.
- Script import đòi gói có ít nhất một file WAV. Hai bài trọng âm C2 đáp ứng việc này; các bài khác không có âm thanh.

## Cú pháp file từ vựng

Các trường cách nhau bằng ` | `. File ngữ pháp và phát âm giữ cú pháp của v1.

| Dòng | Nội dung |
|---|---|
| `#` | khóa, cấp độ, chủ đề, tên bài, mục tiêu |
| `W` | từ, phiên âm hoặc `-`, nghĩa |
| `M` | từ, câu có từ đó, nghĩa đúng, ba nghĩa sai, giải thích |
| `C` | từ, câu có `___`, đáp án đúng, ba đáp án sai, giải thích |
| `A` | từ, gợi ý tiếng Việt, giải thích (ghép chữ cái) |
| `G` | từ, câu có `___` kèm gợi ý, các đáp án chấp nhận cách nhau bằng ` / `, giải thích |
