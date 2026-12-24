# UI overhaul: backend result

2026-12-23. Working tree only; no commit, push or deploy. The user approved the avatar column.

- V15 adds a nullable avatar key to `learner_account`; `PUT /api/accounts/me/avatar`.
- `GET /api/learning/overview`, `GET /api/learning/attempts`, `POST /api/matches/rooms/{id}/leave`.
- Review summary and item history include the question prompt.
- New C1 plans get Vietnamese titles without run codes. Existing lesson rows are unchanged.
- `docs/swagger.json` re-exported: additions only (4 paths, 6 schemas, 3 extended schemas).

Verification: reference profile 91 unit + 130 integration tests and standard profile 89 + 124 pass; 16 Python generator tests pass. V15 applied to the local database when the server started.
