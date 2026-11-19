# ACCOUNT-001 — SRS traceability

Source: [SRS-Website-Hoc-Tieng-Anh.docx](../../../SRS-Website-Hoc-Tieng-Anh.docx), version 1.1, flow 01; verified 2026-11-19. Paragraph numbers refer to the extracted OOXML paragraph sequence, not document page coordinates.

| Requirement | Backend acceptance | Evidence |
|---|---|---|
| FR-01.01/02, scenario 1–2 (paragraphs 35–42) | Email/password registration/login; auto-authenticate registration; no level -> SELECT_LEVEL; configured -> TODAY; B1/B2/C1/C2 options | AuthenticationController, AccountController, AccountFlowIT |
| FR-01.03 (38) | Strip/lowercase unique email; salted password hash; own persisted default and per-area override levels | AccountService, Account/mapper, V2 migration, service/integration tests |
| FR-01.04 (39,43) | Level selection has no mandatory Telegram prerequisite; Angular can navigate to Telegram settings or Today; reopen settings from Profile | API guide client flow; configured login defaults to TODAY; no bot integration in flow 01 |
| ALT-01.01 (45) | Field errors for invalid email/password; duplicate email 409; wrong/unknown credentials share 401 response | AccountExceptionHandler + shared validation advice; negative integration tests |
| ALT-01.02 (46) | Invalid/expired session -> 401 before profile access; login accepts symbolic returnTo, and incomplete setup still goes to SELECT_LEVEL | Security configuration/session authenticator; session/logout/return-target tests |
| AC-01.01 (48) | Register -> select B2 -> skip Telegram client navigation -> valid configured account; login again -> TODAY/B2 | AccountFlowIT.ac0101RegisterSelectB2SkipTelegramAndLoginReturnsToday |
| AC-01.02 (49) | Default B2 + Reading C1 -> effective Reading C1, Listening B2 | AccountFlowIT.ac0102ReadingOverridesDefaultAndListeningInheritsIt |
| SYS-01/02 (27–28) | Spring Boot/PostgreSQL persistence contract; authenticate own profile updates and never accept another owner ID | Security chain, principal-based /me endpoints, isolation tests |

The Today page/actions, actual lessons/review/rooms, Angular screens and Telegram linking/scheduling belong to other repositories/flows. Backend returns navigation hints and effective level data, never fabricated progress. Defaults and permission scope are recorded in [PLAN](PLAN.md); contract in [API](API.md).
