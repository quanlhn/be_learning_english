# Tạo và xuất bản bài C1 ngẫu nhiên

**Cập nhật v2 ngày 03/12/2026:** mỗi bài **15–20 câu**, cho phép dùng lại câu giữa các bài; mỗi bài không có câu trùng. Mặc định vẫn 15 bài/kỹ năng, tổng 75 bài C1. Tool dùng đợt `c1-mix-v2`, plan format 2 và thư mục riêng.

Đợt v1 trước đó đã xuất bản 75 bài 5–6 câu trên Windows, nguồn gồm 400 C1 APPROVED; B2 vẫn có 400 DRAFT. Plan/báo cáo v1 được giữ ở `data/c1-mixed-lessons/`. Đợt v2 được xem trước ở `data/c1-mixed-lessons/c1-mix-v2/windows-plan.json`; phải chạy với `-Publish`/`--publish` để xuất bản thêm đợt mới. Bài đã xuất bản không được tool ghi đè. Ubuntu cần chạy gói chuyển theo mục 2.

Tool: `scripts/generate_c1_lessons.py` + `scripts/approve_draft_questions.py`, Python 3, không cài dependency, dùng các API ADMIN hiện có. Không cần deploy BE/FE hoặc sửa schema.

## Thuật toán và phạm vi

- Mặc định chỉ lấy câu `APPROVED`, level C1, mã bắt đầu `pack:20261202:C1:` thuộc bộ 800 câu. Không chọn B2 hoặc câu chưa duyệt. Nếu cùng family có nhiều bản đã duyệt, chọn bản được duyệt gần nhất.
- Mỗi bài chọn ngẫu nhiên số câu trong khoảng 15–20 bằng seed. Từng lượt chọn ưu tiên câu ít được dùng nhất trong đợt, rồi chủ điểm ít xuất hiện trong bài; các trường hợp ngang nhau được chọn ngẫu nhiên. Thứ tự câu tiếp tục được xáo.
- Câu được phép lặp giữa các bài, nhưng **không lặp trong cùng bài**. Tần suất sử dụng các câu nguồn cùng kỹ năng chênh tối đa 1 lần. Với nguồn 80 câu và 15 bài/kỹ năng, mọi câu đều được dùng, tổng 225–300 lượt câu/kỹ năng (1.125–1.500 cho cả 75 bài). Các câu đọc/nghe vẫn mang đoạn văn/audio tương ứng.
- Có thể cấu hình `--min-questions 15 --max-questions 20`, hoặc `-MinQuestions 15 -MaxQuestions 20` ở helper Windows. BE giới hạn tối đa 50 câu/bài. Nếu nguồn ít hơn mức tối thiểu hoặc tổng dung lượng các bài không thể bao phủ nguồn, tool dừng trước khi tạo bài.
- Lưu JSON plan trước khi tạo bài, pin ID phiên bản câu hỏi, hash nội dung và khoảng số câu/cơ chế tái sử dụng. Cùng nguồn/seed sẽ tái tạo cùng kế hoạch; cùng plan/run ID được dùng để chạy tiếp. Ví dụ topic key mới: `c1-mix-v2-reading-01`. Plan format 1 vẫn đọc được để tiếp tục đợt cũ bằng đúng run ID và file cũ; cấu hình mới cần một đợt mới.
- Gọi API tạo lesson rồi `/publish`; hệ thống hiện có không có trạng thái duyệt riêng cho lesson. `PUBLISHED` làm bài, câu và audio tương ứng khả dụng cho learner.

## 1. Windows

Chạy trong `be_learning_english`, dùng admin Windows đã có và credential file riêng (không gửi mật khẩu qua chat):

```powershell
# Xem trước, không tạo/xuất bản bài:
.\scripts\Invoke-C1LessonGeneration.ps1 -PythonPath 'C:\Users\Admin\.pyenv\pyenv-win\versions\3.11.9\python.exe'
# Tạo và xuất bản đợt v2 theo kế hoạch đã lưu:
.\scripts\Invoke-C1LessonGeneration.ps1 -PythonPath 'C:\Users\Admin\.pyenv\pyenv-win\versions\3.11.9\python.exe' -Publish
```

`-ApproveSources` là lựa chọn rõ để gửi duyệt/duyệt các DRAFT/PENDING_REVIEW C1 trong bộ nguồn trước khi tạo bài. Đã được người dùng cho phép cho đợt này; B2 không đổi. Các lần sau nếu nguồn đã được duyệt có thể bỏ cờ này. Bỏ cả hai cờ `-ApproveSources -Publish` để chỉ xem/lưu kế hoạch nếu đã có đủ câu đã duyệt.

Helper backup DB trước khi ghi, chạy BE tạm trên loopback `18082`, đăng nhập admin hiện có, tạo/xuất bản qua API rồi dừng BE tạm và khôi phục environment. Không tạo user, không reset password. Nếu port bận thì chọn `-Port` khác trước lần đầu; plan đã tạo gắn với URL cũ, cần giữ cùng port khi chạy lại.

Kế hoạch mặc định ở `data/c1-mixed-lessons/c1-mix-v2/windows-plan.json`; sau khi publish có thêm `.result.json` và `windows-plan.csv`. Giữ plan để chạy tiếp. Backup/log nằm ngoài Git trong thư mục `learning-english-backups` của tài khoản Windows. `-RunId`, `-Seed`, `-LessonsPerSkill`, `-MinQuestions`, `-MaxQuestions` có thể cấu hình; khi chạy lại phải khớp plan.

## 2. Chuyển cùng cách chia bài sang Ubuntu VM

**Cách ngắn với gói đã chuẩn bị**, chạy từ PowerShell tại thư mục dự án cha:

```powershell
ssh -p 2222 deploy@127.0.0.1 'mkdir -p uploads/c1-lessons-v2'
scp -P 2222 .\be_learning_english\data\c1-mixed-lessons-v2-ubuntu.tar.gz deploy@127.0.0.1:uploads/c1-lessons-v2/
```

Trên Ubuntu (đổi tên DB nếu `DB_URL` của BE trỏ database khác):

```bash
cd ~/uploads/c1-lessons-v2
tar -xzf c1-mixed-lessons-v2-ubuntu.tar.gz
bash run-ubuntu.sh learning_english_migrated --approve-source
```

Script backup DB rồi duyệt riêng các câu C1 nguồn còn DRAFT/PENDING_REVIEW nếu có, tạo và xuất bản bài đúng kế hoạch Windows. Nhập mật khẩu admin **Ubuntu** khi được hỏi. Bỏ `--approve-source` nếu chỉ muốn dùng câu đã duyệt. Không cần chạy thêm các lệnh thủ công bên dưới khi dùng gói này.

VM cần có bộ câu hỏi gốc và admin `admin@quanlhn.com`. Chuyển **kế hoạch**, không restore DB Windows đè lên VM. Từ PowerShell, tại thư mục dự án cha:

```powershell
ssh -p 2222 deploy@127.0.0.1 'mkdir -p uploads/c1-lessons-v2'
scp -P 2222 .\be_learning_english\scripts\generate_c1_lessons.py .\be_learning_english\scripts\approve_draft_questions.py .\be_learning_english\data\c1-mixed-lessons\c1-mix-v2\windows-plan.json deploy@127.0.0.1:uploads/c1-lessons-v2/
```

Trên **Ubuntu**, kiểm tra tên DB trong `DB_URL` của `/etc/learning-english/app.env`, đổi biến `DB` nếu khác. Sao lưu trước:

```bash
DB=learning_english_migrated
sudo install -d -o postgres -g postgres -m 0700 /var/backups/learning-english
sudo -u postgres pg_dump -p 5432 -Fc -f "/var/backups/learning-english/before-c1-lessons-$(date +%Y%m%d-%H%M%S).dump" "$DB"
# Dừng nếu backup lỗi.
cd ~/uploads/c1-lessons-v2
python3 generate_c1_lessons.py --source-plan windows-plan.json --plan ubuntu-plan.json --publish
```

Nhập mật khẩu **admin Ubuntu** khi được hỏi. Tool ánh xạ câu theo `questionKey` và hash nội dung, pin phiên bản đã duyệt **của VM**; không giả định UUID phiên bản duyệt giống Windows. Số bài, thứ tự câu và cách chia bài giống Windows. Không copy mật khẩu/credential file Windows sang VM.

Nếu VM vẫn còn câu C1 nháp, chạy với lựa chọn duyệt nguồn rõ ràng:

```bash
python3 generate_c1_lessons.py --source-plan windows-plan.json --plan ubuntu-plan.json --approve-source --publish
```

Nếu thiếu câu hoặc nội dung khác Windows, tool dừng để kiểm tra gói nhập. Các câu đã duyệt trước đó giữ nguyên. Mỗi kỹ năng cần tối thiểu 15 câu nguồn để tạo bài có 15 câu khác nhau; nếu chỉ có 15–19 câu, tool lấy tối đa số câu thực tế đó cho mỗi bài.

## 3. Kiểm tra và chạy lại

```sql
SELECT english_level, area, published, COUNT(*)
FROM learning_lesson
WHERE topic_key LIKE 'c1-mix-v2-%'
GROUP BY english_level, area, published
ORDER BY area;
```

Sau khi xuất bản v2, kỳ vọng 5 dòng C1, mỗi kỹ năng 15 bài `published=true`. Kiểm tra số câu từng bài:

```sql
SELECT l.area, l.title, COUNT(*) AS questions
FROM learning_lesson l
JOIN learning_lesson_question q ON q.lesson_id=l.id
WHERE l.topic_key LIKE 'c1-mix-v2-%'
GROUP BY l.id, l.area, l.title
ORDER BY l.area, l.title;
```

Mỗi dòng phải từ 15 đến 20 câu. Trong giao diện học chọn C1 và kiểm tra audio trên trình duyệt.

Chạy lại đúng lệnh, giữ `--plan`, `--source-plan`, seed và run ID để tiếp tục. Tool kiểm tra cả bài DRAFT/PUBLISHED có cùng topic key, nội dung khác sẽ dừng. Mỗi câu/bài dùng transaction riêng; nếu lỗi giữa chừng, các thao tác đã thành công vẫn còn. Kết quả cuối ghi vào `<plan>.result.json` sau khi tất cả bài đã xuất bản/kiểm tra.

Không chạy song song cùng đợt từ hai máy: API hiện tại chưa có khóa tạo lesson theo topic key; tool có khóa file cục bộ và phát hiện topic trùng nhưng không thể bảo đảm chống đua giữa hai máy. Sau crash chỉ bỏ file `.lock` khi chắc không còn tool chạy. Muốn tạo một đợt tiếp theo có thể dùng `--run-id c1-mix-v3 --seed 42 --plan c1-mix-v3.json`; đây là tạo thêm bài mới.

Kiểm thử tool: `python -m unittest discover -s scripts -p test_generate_c1_lessons.py -v`.
