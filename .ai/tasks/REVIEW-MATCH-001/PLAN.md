# REVIEW-MATCH-001 — SRS flows 03 and 04

Date: 2026-11-19. Requirements: SRS v1.1 paragraphs 112–187 (FR-03.01–14, AC-03.01–05, FR-04.01–04, AC-04.01–02). The user authorizes feature/schema changes needed for these flows. Do not run production migrations, change framework versions/dependencies, deploy, commit or overwrite existing uncommitted flow 02 work.

## Flow 03
- Extend the existing owner/knowledge inbox with due summary/status, append-only source history, streak/schedule, filtered due selection, fixed review sessions, variant choice, hint usage, resume and summary.
- Reuse reviewed immutable question versions/grader through a narrow QuestionBank service; review never accesses learning repositories. Avoid circular service injection: learning -> inbox, review sessions -> question bank, question bank -> existing codec/grader only.
- Snapshot due items once per session, one occurrence per knowledge item, ordered dueAt then ID. Prefer another approved same-area/level variant; fall back to original. Existing sessions remain answerable even if a later event changes the due date.
- Track hints on the server via a dedicated mutation; clients cannot declare an independent answer after retrieving a hint. Persist answer, grade, hint, source/version/time and original nextDueAt atomically. Repeat UUID/payload returns exact stored result without rescheduling/history duplication.
- Defaults (SRS leaves algorithm unspecified): wrong +15m, correct with hint +6h, independent correct +1d doubling by streak capped at 30d; all configurable/validated. New mistakes due immediately/reset streak. Summary distinguishes no history/not yet due and returns next due time.
- Shared source history supports WEB_LESSON, QUICK_MATCH, REVIEW and a trusted TELEGRAM ingestion contract. Actual Telegram linking/webhook/scheduling remains flow 05; test the internal source integration without claiming a live bot.
- Additive migrations keep V1–V3 immutable; backfill existing web mistake history from saved submission JSON using a portable Flyway Java migration. Preserve existing inbox response fields; nullable lesson/web-submission refs allow non-web sources.

## Flow 04
- Session/CSRF-secured room creation/configuration, invite code, join/reconnect, own readiness, host-only start, shared timed question view, idempotent answer receipts, final leaderboard and own mistakes.
- REST polling (no new transport dependency). Server UTC timeline controls all question openings/deadlines; boundary at deadline is late. Do not reveal scores, correct keys or explanations during play. Grade only approved scored question types; self recordings excluded.
- Defaults: 2–8 players, 1–20 questions, 5–120 seconds/question. Host starts with >=2 players and all ready. Configuration changes in WAITING reset readiness. Existing member reconnects retain identity/answers even after start/full room; new joins then fail.
- Same pinned versions for everyone; one answer/player/question before its deadline. Client time/score is never trusted. Correct=1; wrong/skipped=0; sum time of correct answers only, equal metrics share competition rank. Public rows contain rank/displayName/score/correctAnswers/time only; never account/email/private answers.
- Finalization records wrong answered items in review; skipped questions stay in own errors but never create review mistakes. Room finalization transaction is idempotent; owner locks sorted consistently before review updates. Other room operations never take an owner lock then an existing room lock.
- Persist results before exposure. A scheduled sweep finalizes elapsed rooms without requiring a connected client; read/write requests also reconcile elapsed time. Poll responses include serverTime/deadline for UI clocks. No leave/kick/admin/bot/UI feature is invented.

## Verification/handoff
1. Snapshot working files/Git status, implement migrations/domain/service/API with existing conventions and safe errors.
2. Unit scheduling/ranking/deadline tests and real JPA/security/HTTP tests: all ACs, source dedup/backfill, hints, due exclusion, variants, resume, replay/concurrency/rollback, host/member authorization, capacity/reconnect/deadlines/ties/private results and scheduled finalization.
3. Run standard + reference clean verify; inspect final JAR and existing migration hashes, review only new task changes against baseline and preserve pre-existing diff. PostgreSQL gate only on dedicated test DB if available; no production actions.
4. Update review/match and affected learning/account/platform memory, API/DB/security/testing/readmes, task API/RESULT and source-backed index.
