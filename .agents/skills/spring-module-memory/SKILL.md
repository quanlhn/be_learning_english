---
name: spring-module-memory
description: Update source-backed module memory and task results after a Spring Boot change, without rewriting unrelated documentation.
---
# Incremental module memory

Read `.ai/INDEX.md`, the affected module SUMMARY and the task plan/result. Establish changed files using Git diff when available; without Git, use the task's explicit changed-file inventory and state that limitation.

- Update `SUMMARY.md` when entry points, behavior or boundaries change; keep it short and link actual source/tests with a verification date.
- Update `FILES.md` only for changed source responsibilities/paths and `LOGIC.md` only for changed flows, invariants or transactions.
- Append a task entry to `HISTORY.md` with exact checks/results and unresolved risks. Use “no Git repository” when no commit exists; do not invent one.
- Write `.ai/tasks/<TASK-ID>/RESULT.md` with behavior, files, exact commands and Passed/Failed/Not run/Blocked outcomes. Never infer a pass from unexecuted tests.
- Register new modules in `.ai/INDEX.md`; use `.ai/modules/_template` when a new module actually exists. Do not copy all source or duplicate unchanged domain docs.

Source and executable tests override memory. Keep secrets, request bodies and personal data out of notes. Do not modify business source or grant new permissions while updating memory.
