---
name: spring-feature
description: Implement a Spring Boot feature by reusing existing architecture, testing, reviewing and updating module memory.
---
# Feature Workflow
1. Read `.ai/INDEX.md` and affected module `SUMMARY.md`; locate actual code/test symbols.
2. Clarify acceptance criteria from supplied task; do not invent business rules.
3. Map Controller/DTO/validation/Service/Repository/Entity/migration/security impacts.
4. Record a scoped PLAN for non-trivial work; get approval for breaking API, auth, schema, dependencies.
5. Implement minimal changes consistent with current patterns, add targeted tests.
6. Run available relevant tests/build, inspect `git diff`, record failures accurately.
7. Update module SUMMARY/FILES/LOGIC/HISTORY only as needed and task RESULT.
