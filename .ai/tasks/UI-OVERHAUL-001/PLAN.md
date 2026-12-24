# UI-OVERHAUL-001 (BE part)

Scope: additive support for the learner UI rework. No breaking API change.

1. V15: nullable `learner_account.avatar` (whitelisted keys). Approved by the user on 2026-12-23. No file upload.
2. `PUT /api/accounts/me/avatar`; `avatar` added to AccountResponse (null = client picks a default).
3. `GET /api/learning/overview`: published lesson counts and own completed lessons per area/level.
4. `GET /api/learning/attempts`: own attempt history, paged.
5. `POST /api/matches/rooms/{id}/leave`: leave a WAITING room; host role passes on, an empty room is removed.
6. `generate_c1_lessons.py`: learner-facing titles for new plans. Applied plans are pinned and stay unchanged; existing rows are not migrated, the FE cleans them for display.

Tests: AccountFlowIT, LearningFlowIT, MatchFlowIT, OpenApiContractIT, Python generator tests, `clean verify`.
