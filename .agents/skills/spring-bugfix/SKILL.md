---
name: spring-bugfix
description: Trace and fix a backend bug with reproduction, minimal patch, regression test and concise technical memory updates.
---
# Bugfix
1. Record symptom, expected/actual, reproduction and evidence, distinguishing unknowns.
2. Trace API/request path, service, repositories, transactions and external calls using targeted searches.
3. Add a failing regression test if feasible, identify root cause before patch.
4. Apply minimal fix; do not rewrite unrelated behavior.
5. Run regression test and impacted checks; inspect git diff.
6. Update task RESULT and module history, including root cause and prevention.
