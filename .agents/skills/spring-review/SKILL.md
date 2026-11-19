---
name: spring-review
description: Read-only Java Spring Boot code review for regressions, authorization, transactions, API compatibility and test gaps.
---
# Review
1. Inspect changed files/diff and affected tests only.
2. Check auth/authz, validation, sensitive logs, exception contract, SQL/ORM queries, transaction scope, race conditions and idempotency.
3. Check API compatibility, database migrations and rollback risk.
4. Run focused tests if permitted; do not mutate source in read-only review mode.
5. Report findings by severity with precise file and line reference, then remaining risks and test coverage gaps.
