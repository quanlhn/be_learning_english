# TELEGRAM-001 — SRS traceability

Verified 2026-11-20 against [SRS](../../../SRS-Website-Hoc-Tieng-Anh.docx), paragraphs 189–240; review cross-source requirements FR-03.05/07/14 and AC-03.01/04 also apply.

| Requirement | Source / executable evidence |
|---|---|
| FR-05.01/02 | TelegramController settings/link-token/disconnect, hashed one-time expiring code, one private Telegram identity/account; TelegramFlowIT link expiry/reuse/replacement/conflict/security tests |
| FR-05.03, AC-05.01 | TelegramTimes weekly IANA/DST next run; persisted schedule; QuestionBank new selection excluding studied/reserved knowledge; due selector + variant; times/selection/flow tests |
| FR-05.04, ALT-05.01 | V7 delivery/outgoing/slot uniqueness and pinned version IDs; pause/unlink cancellation, skip reasons, no partial tests; flow and native HTTP tests |
| FR-05.05 | Numbered plain-text prompts, letter mapping, 1 or 3–5 answers, reviewed syntax/explanations and suitable HTTPS MP3/M4A audio; format/flow/gateway tests |
| FR-05.06, AC-05.02 | Reply chat/message ID + current linked generation, stored original versions, late reply to an older delivery; deduplicated update receipt and original result replay |
| FR-05.07, ALT-05.02, AC-05.03 | Complete unique numbered test syntax; all answers validated before grading writes; invalid response gets guidance without grade/review side effect, valid retry works |
| FR-05.08, FR-03.05/07/14 | One first valid grade/receipt, atomic delivery/result/history/review writes, shared due schedule; flow concurrent/rollback tests and real Tomcat cookie + secret-webhook path |
| User: connection guide | [TELEGRAM-SETUP](../../../docs/TELEGRAM-SETUP.md): BotFather/env/HTTPS setWebhook, account linking, schedule/pause/reply/history and troubleshooting |
| User: one Swagger file | [swagger.json](../../../docs/swagger.json), runtime OpenAPI customizers, unique DTO schema names, per-operation request/success/error examples; OpenApiContractIT compares live controller routes, resolves refs and checks example fields/enums/limits |

No new dependency, live bot message, production DB migration or deployment. Existing flows 01–04 remain regression-tested. [PLAN](PLAN.md), [API](API.md), [RESULT](RESULT.md).
