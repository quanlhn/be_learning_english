# Bộ 800 câu B2/C1

Biên soạn 02/12/2026. Nội dung gốc, không chép đề thi. **B2/C1 là mức biên soạn dự kiến, chưa phải kết quả chuẩn hoá CEFR.** Toàn bộ nhập ở trạng thái **DRAFT**, cần admin duyệt trước khi xuất bản. Không có bài học/đáp án nào được tự động mở cho learner.

| Kỹ năng | B2 | C1 | Nội dung |
|---|---:|---:|---|
| VOCABULARY | 80 | 80 | Nghĩa tiếng Anh của từ trong ngữ cảnh tiếng Anh |
| GRAMMAR | 80 | 80 | 20 chủ điểm/cấp độ, mỗi chủ điểm 4 câu |
| PRONUNCIATION | 80 | 80 | Nhận biết trọng âm chính từ giọng en-US |
| READING | 80 | 80 | 10 bài đọc/cấp độ, mỗi bài 8 câu |
| LISTENING | 80 | 80 | 10 bài nghe/cấp độ, mỗi bài 8 câu |
| **Tổng** | **400** | **400** | **800 câu trắc nghiệm, mỗi câu 4 lựa chọn** |

- `questions.csv`: UTF-8 BOM, mở bằng Excel; có đề, đoạn đọc, lựa chọn, đáp án, giải thích, transcript và tên audio. File chứa đáp án riêng, không đưa vào thư mục public của FE.
- `questions.json`: định dạng BE, ID cố định; `audio-manifest.json`: lời đọc và ID audio.
- `audio/`: 180 WAV PCM 16 kHz/16-bit/mono, gồm 160 từ và 20 bài nghe. Audio tổng hợp bằng **Microsoft Zira Desktop, en-US**, cần nghe duyệt; không phải bản thu người bản ngữ. Bài phát âm trong gói này là trắc nghiệm trọng âm, không phải bài ghi âm shadowing.
- `import.sql`: chứa cả câu hỏi và bytea audio, chạy độc lập bằng psql trên Windows/Ubuntu; `validation.json`: SHA-256 các file nhập.
- `lexicon.txt`, `grammar.txt`, `reading.txt`, `listening.txt`: nguồn biên soạn. Phải build lại gói sau khi sửa nguồn.

## 1. Nhập vào PostgreSQL Windows

Chạy tại thư mục `be_learning_english`. Script đọc riêng `DB_URL/DB_USERNAME/DB_PASSWORD` từ `.env`, không in mật khẩu; chỉ nhận database localhost khớp `-ExpectedDatabase` (mặc định `learning_english`).

```powershell
.\scripts\Import-QuestionPack.ps1 -Inspect
.\scripts\Import-QuestionPack.ps1 -Migrate
```

`-Migrate` áp dụng migration còn thiếu bằng Flyway từ JAR standard mới, không chạy HTTP/bot/worker. Cần build JAR trước: `mvn clean verify`. Script sao lưu toàn DB ra `$env:USERPROFILE\learning-english-backups` trước khi nâng schema/nhập. Không dùng JAR reference.

**Phải có tài khoản ADMIN trong DB đích.** Nếu chưa có, tạo qua [bootstrap API](../../docs/ADMIN-AUTHORING.md), rồi chạy lại script; không tự tạo user/cấp quyền. Nếu có nhiều admin, mặc định dùng admin có UUID nhỏ nhất làm chủ bản nháp; chỉ định người quản lý bằng `-AdminEmail 'EMAIL_ADMIN_THUC_TE'`. Không dùng mật khẩu mẫu.

**Kết quả Windows ngày 02/12/2026:** đã backup, nâng schema lên V13, tạo **admin@quanlhn.com** sau khi người dùng cho phép rõ, và nhập thành công **800 DRAFT + 180 audio** vào `learning_english`. Nhập lại đã kiểm tra không trùng. Mật khẩu admin Windows nằm riêng tại `C:\Users\Admin\learning-english-backups\question-pack-windows-admin.txt`, chỉ chủ tài khoản Windows đọc được; không phải mật khẩu tài khoản Ubuntu. Không cần chạy lại bước tạo admin. Helper `Initialize-QuestionPackAdmin.ps1` đã gọi API bootstrap qua BE tạm trên loopback 18081 và dừng BE tạm sau khi xong, không thay đổi cấu hình/bật bootstrap trên BE thường chạy.

## 2. Bổ sung cùng bộ câu hỏi lên Ubuntu VM

Không restore toàn DB Windows đè lên DB VM đang nhận dữ liệu. Dùng cùng `import.sql` để thêm nội dung, giữ user/tiến độ riêng của VM. BE trên VM phải đã deploy V13 và có admin riêng; ID tài khoản hai máy không cần giống nhau.

**Cách ngắn với gói đóng sẵn**, chạy PowerShell từ thư mục dự án cha:

```powershell
ssh -p 2222 deploy@127.0.0.1 'mkdir -p uploads/question-pack-800'
scp -P 2222 .\be_learning_english\data\question-pack-b2-c1-800-ubuntu.tar.gz deploy@127.0.0.1:uploads/question-pack-800/
```

Mật khẩu SSH được hỏi trực tiếp. Sau đó trên **Ubuntu**:

```bash
cd ~/uploads/question-pack-800
tar -xzf question-pack-b2-c1-800-ubuntu.tar.gz
# Đổi tên DB nếu BE đang trỏ database khác.
bash import-ubuntu.sh learning_english_migrated admin@quanlhn.com
```

Script tự kiểm tra hash, V13, email/role admin; backup DB và nhập bằng transaction. Không tạo tài khoản/cấp quyền, không xóa DB. Có thể bỏ qua các lệnh nhập thủ công bên dưới nếu dùng script này.

**Windows**, tại thư mục dự án cha, với SSH NAT cổng 2222:

```powershell
$pack = '.\be_learning_english\data\question-pack-b2-c1-800'
ssh -p 2222 deploy@127.0.0.1 'mkdir -p uploads/question-pack-800'
scp -P 2222 "$pack\import.sql" "$pack\validation.json" deploy@127.0.0.1:uploads/question-pack-800/
```

**Ubuntu**, trong phiên SSH của bạn:

```bash
# Đổi tên này nếu DB_URL trong /etc/learning-english/app.env trỏ DB khác.
DB=learning_english_migrated
PACK="$HOME/uploads/question-pack-800"
ls -lh "$PACK/import.sql" "$PACK/validation.json"
sha256sum "$PACK/import.sql"
cat "$PACK/validation.json"
# Đối chiếu hash import.sql với validation.json; chỉ tiếp tục nếu khớp.

sudo -u postgres psql -p 5432 -d "$DB" -c 'SELECT version,success FROM flyway_schema_history ORDER BY installed_rank DESC LIMIT 3;'
sudo -u postgres psql -p 5432 -d "$DB" -c "SELECT COUNT(*) AS admins FROM account_role WHERE role='ADMIN';"
```

Chỉ tiếp tục nếu migration tới V13 thành công và có admin. Backup rồi nhập:

```bash
BACKUP_TAG=$(date +%Y%m%d-%H%M%S)
sudo install -d -o postgres -g postgres -m 0700 /var/backups/learning-english
sudo -u postgres pg_dump -p 5432 -Fc -f "/var/backups/learning-english/$BACKUP_TAG-before-pack.dump" "$DB"
# Nếu pg_dump lỗi, dừng ở đây.
sudo install -o postgres -g postgres -m 0600 "$PACK/import.sql" /var/backups/learning-english/question-pack-800.sql
sudo -u postgres psql -X -q -p 5432 -d "$DB" -v ON_ERROR_STOP=1 -f /var/backups/learning-english/question-pack-800.sql
```

Có thể thêm `-v admin_email='EMAIL_ADMIN_THUC_TE'` vào lệnh psql để chọn admin quản lý bản nháp. Sau nhập, không cần restart BE; mở `/admin/questions`, lọc B2/C1 và kỹ năng để duyệt, ghép bài, xuất bản qua chức năng quản trị hiện có.

## 3. Kiểm tra kết quả

SQL kiểm tra trên từng DB:

```sql
SELECT english_level, area, status, COUNT(*)
FROM authoring_question
WHERE question_key LIKE 'pack:20261202:%'
GROUP BY english_level, area, status
ORDER BY english_level, area, status;
```

Lần nhập đầu phải có **10 dòng, mỗi dòng 80 DRAFT**. Khi đã duyệt, tổng mỗi cấp độ/kỹ năng vẫn là 80 dù trạng thái có thể khác. Audio mẫu lưu tại `shadowing_media.payload` (bytea), không hết hạn theo retention bản ghi learner.

Nhập dùng transaction và ID cố định: chạy lại gói không tạo trùng, không ghi đè câu đã sửa; nếu nội dung hiện có khác, transaction bị huỷ để xử lý riêng. Không có lệnh xóa dữ liệu. Nếu lỗi, xem thông báo trước tiên; không dùng `--clean`/reset/checksum repair.

## 4. Tái tạo và kiểm tra gói

```powershell
python .\scripts\build_question_pack.py
powershell.exe -NoProfile -File .\scripts\Generate-QuestionPackAudio.ps1
python .\scripts\build_question_pack.py --finalize
mvn '-Dtest=QuestionPackIT' test
```

Python 3 chỉ dùng thư viện chuẩn, audio cần giọng Zira đã cài trên Windows. Trước khi tái tạo audio đã sửa lời, lưu bản cũ và tạo phiên bản gói mới; script mặc định giữ WAV đã tồn tại. Không sửa bộ đã nhập rồi dùng cùng ID để ép cập nhật; chỉnh sửa qua workflow revision hoặc tạo pack version mới.
