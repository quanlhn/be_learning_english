# Safe workspace helpers

Run with Python 3.11+ from any directory; scripts resolve the repository root from their own location. Standard library only.

- `repo_inventory.py`: path-only source/build/resource inventory -> `.ai/generated/repo-inventory.json`.
- `module_index.py`: Java path groups under the configured `com.learningenglish` base package -> `module-index.json`. Update base only after an approved package change.
- `check_memory.py`: source mtimes newer than module SUMMARY -> `memory-check.json`. A heuristic, not proof of freshness or semantic correctness.
- `task_summary.py`: task names/document titles -> `task-summary.json`; never rewrites results.
- `git_change_report.py --task TASK-ID --base HEAD`: draft task RESULT with Git changed/untracked paths. Requires Git/base commit, validates task ID and refuses to overwrite existing RESULT. Fill its draft findings from actual source/tests.

Outputs contain no source contents. Inventory helpers overwrite only their generated report. Git report creates only the specified task's RESULT. No business source, migration or Git state is mutated.
