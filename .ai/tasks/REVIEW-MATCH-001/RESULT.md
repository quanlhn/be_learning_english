# REVIEW-MATCH-001 — kết quả luồng 03 và 04

Hoàn tất backend ngày 2026-11-19 theo SRS v1.1. [Yêu cầu/traceability](REQUIREMENT.md), [kế hoạch](PLAN.md), [API tích hợp client và cấu hình](API.md), [quyết định thiết kế](../../decisions/0004-review-schedule-and-quick-matches.md).

## Hành vi đã triển khai

- Luồng 03: một mục ôn cho mỗi owner/knowledge, lịch sử nguồn WEB_LESSON/QUICK_MATCH/REVIEW/TELEGRAM, tổng đến hạn và trạng thái trống, lọc/chốt lượt theo hạn, ưu tiên biến thể đã duyệt, gợi ý được server ghi nhận, tiếp tục lượt và kết quả. Lịch sai/có gợi ý/độc lập mặc định 15 phút/6 giờ/1 ngày tăng dần tối đa 30 ngày; cấu hình được kiểm tra. Retry trả đúng snapshot cũ, không hẹn lại hoặc tăng lịch sử.
- Luồng 04: host tạo/cấu hình phòng, mã mời, tham gia/sẵn sàng/bắt đầu, reconnect, đề chung theo timeline server, mỗi người một câu trả lời hợp lệ trước hạn, kết quả chung và lỗi sai của chính mình. Đúng=1, hòa điểm xét thời gian của câu đúng, bằng nhau đồng hạng. Board chỉ công khai năm fields. Câu đã trả sai vào review; bỏ qua chỉ hiện trong lỗi cá nhân.
- Job hoàn tất phòng hết giờ khi không còn client; request cũng reconcile. Room/owner locks, ràng buộc duy nhất và transaction bảo vệ gửi đồng thời, số chỗ, retry và finalization. Lỗi ghi review rollback toàn bộ kết thúc trận rồi có thể thử lại.
- Giữ session LEARNER/CSRF và API luồng 01/02; không thêm dependency hay đổi framework. Dữ liệu bài học/phiên bản do người biên soạn cung cấp.

## Files và migration

| Phạm vi | Thay đổi |
|---|---|
| [review](../../../src/main/java/com/learningenglish/review) | Mở rộng inbox; history/session/entry/response, schedule policy/configuration, DTO/controller/service/repository |
| [match](../../../src/main/java/com/learningenglish/match) | Room/player/answer, HTTP API, ranking, transaction service và deadline job |
| [learning](../../../src/main/java/com/learningenglish/learning) | QuestionBank dùng lại content/grader, paged candidates, optional hint tương thích cũ, source/answer/feedback khi ghi lỗi web, dùng chung safe errors |
| [shared](../../../src/main/java/com/learningenglish/shared) | UTC Clock/scheduling và JSON snapshot |
| [V4](../../../src/main/resources/db/migration/V4__extend_review_history_and_sessions.sql), [V5 Java](../../../src/main/java/db/migration/V5__Backfill_web_mistake_history.java), [V6](../../../src/main/resources/db/migration/V6__create_quick_matches.sql) | Schema review/history/session; backfill mọi lỗi web cũ từ saved JSON, giữ count/due; schema phòng đấu. V1–V3 không sửa |
| [tests](../../../src/test/java/com/learningenglish), [reference assertion](../../../src/reference-test/java/com/learningenglish/reference/ReferenceItemIT.java) | Thêm 35 tests, cập nhật migration expectation 3→6; giữ toàn bộ kiểm thử cũ |

## Kiểm chứng đã chạy

| Lệnh | Kết quả |
|---|---|
| `mvn -B -ntp '-Dmaven.repo.local=.ai/generated/m2' -Preference clean verify` | BUILD SUCCESS, 39 unit + 73 integration = **112**, không fail/error/skip; 44.004s |
| `mvn -B -ntp '-Dmaven.repo.local=.ai/generated/m2' clean verify` | BUILD SUCCESS, 37 unit + 67 integration = **104**, không fail/error/skip; 41.661s |

Evidence: `.ai/generated/review-match-reference-build.log`, `review-match-standard-build.log`, `review-match-final-reference-reports`, `review-match-test-summary.json`; bản chuẩn nằm trong `target`, reports Surefire/Failsafe hiện tại là bản chuẩn. Không dùng `test` để thay thế integration lifecycle.

ReviewSchedulePolicyTest/MatchRankingTest kiểm tra thuật toán và đồng hạng. ReviewFlowIT/MatchFlowIT kiểm tra AC, due/variant/hints/history, privacy/CSRF, resume/retry, deadline đầu/cuối/giữa, reconnect/capacity, job completion, rollback và thực thi đồng thời. QuestionBankIT dùng selection thật để loại draft/malformed/self-recording. ReviewHistoryMigrationIT tạo dữ liệu V3 rồi migrate V6, xác nhận hai lỗi cũ được backfill mà count/due không đổi. ReviewMatchHttpIT dùng Tomcat thật và hai JDK HttpClient cookie sessions chạy account→match→leaderboard/private mistakes→review→retry/history. Các test cũ và reference/prod isolation vẫn pass.

JAR chuẩn được kiểm tra có controllers/V4/V5/V6, không có reference/H2/test resources/offline examples. Chạy chính JAR bằng PropertiesLauncher với H2/test resources **bên ngoài** artifact: health UP, register 201, rotate session, CSRF 403 khi thiếu, logout 204 rồi private route 401. Startup log xác nhận Java V5 được discover từ JAR và Flyway lên V6. Evidence `.ai/generated/review-match-artifact-flow-result.json`, `review-match-artifact-flow.log`; process smoke được dừng trong finally.

## Review và giới hạn

Đối chiếu snapshot trước task tại `.ai/generated/REVIEW-MATCH-001-baseline`, giữ nguyên thay đổi luồng 02 vốn có trong working tree; không reset/commit. POM, account runtime và migration V1–V3 được kiểm tra không đổi. Diff riêng task: `.ai/generated/review-match-changes.diff`, danh sách `review-match-change-list.json`. Kiểm tra local Markdown links, inventory/module memory/task summary và whitespace; source/tests là bằng chứng chính.

PostgreSQL thực **chưa kiểm chứng**: không có TEST_DB_URL, không có psql, localhost:5432 không mở. Tất cả integration/upgrade/smoke trên H2; dùng gate trong [TESTING](../../TESTING.md) với DB PostgreSQL disposable trước triển khai. Không chạy migration production hay deploy.

REST polling cần client đồng bộ theo serverTime/deadline. Angular UI, nội dung/media production và Telegram linking/webhook/send scheduler không thuộc task; TELEGRAM hiện là hợp đồng ingestion nội bộ đáng tin cậy đã kiểm thử, bot thật thuộc luồng 05. Session vẫn in-memory theo kiến trúc hiện có.

Đã cập nhật module review/match và affected learning/platform/account/reference memory; INDEX/API_INDEX/ARCHITECTURE/DATABASE/SECURITY/TESTING/ENVIRONMENTS/PROJECT_OVERVIEW, ADR, AGENTS, README/setup và migration README. Không thay đổi tài liệu task cũ hay nội dung SRS.
