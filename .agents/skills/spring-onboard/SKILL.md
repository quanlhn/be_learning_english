---
name: spring-onboard
description: Discover an existing Java Spring Boot repository and create a concise source-backed AI project map without changing business code.
---
# Onboarding
1. Inspect README, build files, wrapper, Java toolchain, src roots, relevant config names, tests, Git structure.
2. Inventory packages/class names without dumping full source; discover domains and module boundaries.
3. Sample representative controllers/services/repositories/entities/tests to establish conventions; verify each against source paths.
4. Identify security, persistence, API conventions, test/testcontainers/migration mechanisms. Never read secrets into notes.
5. Update `.ai/INDEX.md`, overview, architecture, conventions, API/DB/security maps and prioritized module summaries.
6. If huge, create coverage inventory (mapped/unmapped) and continue in batches. Never claim exhaustive understanding without evidence.
7. Do not modify runtime source, dependencies or database. Report verified items, unknowns and next onboarding batches.
