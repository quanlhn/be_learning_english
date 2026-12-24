# TELEGRAM-SCHEDULE-003 — 2026-12-24

The owner approved [the schema proposal](../../../docs/TELEGRAM-SCHEMA-PROPOSAL.md) on 2026-12-24. Committed, applied to the local database and deployed to the Ubuntu VM later the same day, at the owner's request.

**Done.** V17; 1–10 questions; 1–6 times a day; one reminder per scheduled lesson; quiet hours; check mark on the chosen button; Telegram page on the web; swagger.json exported. Behaviour: [LOGIC](../../modules/telegram/LOGIC.md), [guide](../../../docs/TELEGRAM-SETUP.md).

**Deviation from the proposal.** Buttons keep the check mark after grading instead of being removed, to avoid up to 10 extra edits next to the result.

**Tests, all passed.** Backend 305 on H2 (run in two parts). Telegram 86 on a scratch PostgreSQL 18, including TelegramScheduleMigrationIT (V16 with rows to V17). Frontend 137, build OK. Browser: add times, error for a time in quiet hours, save, reload, 1280 and 360 px, against a real backend on PostgreSQL.

**Independent review.** Two rounds, verdict "daily use: yes". Round 1: three medium and five low findings fixed or documented. Round 2 confirmed the fixes; its two low findings (withdrawn lesson, second reminder after a repeat) were fixed with a test but not reviewed again.

**Not tested.** Live bot, the owner's own data, real phone.

**Accepted.** A review repeated by the schedule while offline may arrive in quiet hours. On DST change days quiet hours may end late in zones that have DST. A reminder pending during a rollback to the old JAR is lost.
