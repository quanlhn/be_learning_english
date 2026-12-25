# Gói bài học v4

Gói này thêm bài Ngữ pháp, Phát âm, Đọc và Nghe từ B1 đến C2, không có từ vựng. Trọng tâm là những ô còn ít bài sau v1 và v2: C2, Phát âm C1 và Đọc B2.

**Ai đã đọc lại:** Claude (AI) viết toàn bộ câu hỏi, lời giải thích, 34 bài đọc và 27 kịch bản nghe. Chính Claude đọc lại và sửa. Chưa có giáo viên hay người bản ngữ nào duyệt gói này.

| Kỹ năng | B1 | B2 | C1 | C2 | Tổng |
|---|---|---|---|---|---|
| Ngữ pháp | 6 bài, 60 câu | 6 bài, 59 câu | 8 bài, 80 câu | 10 bài, 100 câu | 30 bài, 299 câu |
| Phát âm | 6 bài, 44 câu | 7 bài, 52 câu | 10 bài, 76 câu | 10 bài, 76 câu | 33 bài, 248 câu |
| Đọc | 5 bài, 40 câu | 10 bài, 80 câu | 7 bài, 56 câu | 12 bài, 108 câu | 34 bài, 284 câu |
| Nghe | 10 bài, 80 câu | 7 bài, 56 câu | 8 bài, 64 câu | 11 bài, 99 câu | 36 bài, 299 câu |
| Tổng | 27 bài, 224 câu | 30 bài, 247 câu | 33 bài, 276 câu | 43 bài, 383 câu | **133 bài, 1130 câu** |

- **Bài đọc:** viết mới, chia 6–10 đoạn. Bài về khoa học, lịch sử dựa trên sự kiện có thật; một phần đã đối chiếu trên web, phần còn lại viết theo kiến thức sẵn có. "The Wrong Suitcase", "The Tuner", "The Last Winter at the Lighthouse", "The Man Who Sets Type by Hand", "The Joke That Would Not Cross the Border" và các bài kể ở ngôi thứ nhất là chuyện hư cấu.
- **Bài nghe:** 9 bài dùng giọng người thật trong `listening-pack__2026-12-23` (8 bài VOA, 1 bài LibriTTS), giữ nguyên câu ghi nguồn. 27 bài còn lại do hai giọng Windows (Zira, David) đọc. Không dùng bài CDC.
- **Phát âm:** giọng máy. Đã đối chiếu âm vị máy phát ra với phiên âm, nhưng chưa có ai ngồi nghe. Giọng máy không đọc dạng yếu của have, to, of; ghi chú trong bài nhại mẫu tả cách người thật nói.

## Đưa vào ứng dụng

Chạy trong thư mục `be_learning_english`. Lệnh thứ hai ghi vào database thật và tự sao lưu trước khi ghi.

```powershell
./mvnw.cmd -DskipTests package
powershell -ExecutionPolicy Bypass -File scripts/Import-LessonPack.ps1 -PackDirectory data/lesson-pack-v4
```

**Không thêm `-HidePrevious`.** Tùy chọn đó ẩn mọi bài cũ không thuộc gói nào trong các kỹ năng có ở gói này.

## Dựng lại và kiểm tra

Cần dựng lại khi sửa file trong `source/`, hoặc sau khi clone vì file WAV không nằm trong git. Cần Windows có giọng Zira và David.

```powershell
python -I scripts/build_lesson_pack.py --assets ../../dic-asset --pack data/lesson-pack-v4
python -I scripts/check_lesson_pack.py --pack data/lesson-pack-v4 --against data/lesson-pack-v1 data/lesson-pack-v2 --sources ../../dic-asset
```

- Lệnh dựng ghi vào `<assets>/used_sources.csv`. Lần dựng hiện tại dùng một bản sao của file đó, nên sổ gốc trong `dic-asset` chưa có các nguồn của v4. Danh sách nguồn đã dùng nằm ở `used-sources.csv` trong gói.
- Từ v4, đáp án đúng được chia đều bốn vị trí. Lệnh kiểm tra xem thêm: độ dài và số đoạn của bài tự viết, bảng từ của bài đọc và nghe.
- Lệnh kiểm tra **không** biết đáp án có đúng tiếng Anh hay không, cũng không biết câu có đáp án thứ hai. Việc đó phải có người đọc.
- Cảnh báo ở `parallelism #4` là cố ý: câu đó dạy cách lặp lại cùng một dạng từ.

## Cú pháp mới so với v1 và v2

Các trường cách nhau bằng ` | `.

| Dòng | Dùng ở | Nội dung |
|---|---|---|
| `P` | Đọc, Nghe tự viết | một đoạn văn, hoặc một lượt nói dạng `Tên: lời nói` |
| `Y` | Nghe tự viết | giọng của từng người: `Mai = Zira ; Tom = David` |
| `R`, `X` | Đọc, Nghe | mẹo làm bài, lỗi hay gặp |
| `Q` | Phát âm | từ hoặc câu máy đọc, phiên âm hoặc `-`, câu hỏi, đáp án đúng, các đáp án sai, giải thích |
| `S` | Phát âm | thêm trường cuối `ipa` nếu máy đọc sai từ và phải đọc theo phiên âm |

Bài đọc và nghe tự viết đặt khóa không có `v4-`; lệnh dựng tự thêm.

Ngày 25/12/2026 gói đã được nhập thử vào một PostgreSQL tạm, sau v1 và v2: 133 bài tạo mới, 0 lỗi; nhập lần hai báo 133 bài không đổi. Chưa nhập vào database thật.
