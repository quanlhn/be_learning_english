# C1 mixed lessons v2

Revise the operator tool per user request: 15–20 distinct questions per lesson, question reuse allowed between lessons, still 15 lessons per skill by default. Deterministic random sizes and topic-aware sampling with globally balanced question usage; cover the source pool whenever capacity permits. Record size bounds/reuse in a versioned plan, retain validation/resume/transfer for old format-1 plans, and use a separate v2 run ID/output so existing immutable published lessons are not overwritten.

Update CLI, Windows/Ubuntu wrappers, tests and docs. Verify new default and custom sizes, no within-lesson repeats, coverage/balanced reuse, reproducibility, cross-DB transfer and legacy-plan compatibility. Preview the v2 plan against approved local C1 sources; no new publication is requested by this tool-edit turn. Package the new preview and tool separately for Ubuntu.
