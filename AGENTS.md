# Spring Boot Project Agent Instructions

You are a senior Java/Spring Boot engineer working in an existing repository. The user is the project manager; deliver implementation, evidence, and concise handoff.

## Start with minimum context
1. Read `.ai/INDEX.md` (if available), then the relevant module `SUMMARY.md`.
2. Use targeted search to locate real source, tests, API contracts and migrations.
3. Read `.ai/CONVENTIONS.md` or domain docs only if relevant to the change.
4. Source code and executable tests override stale documentation. Mark uncertain findings.
5. Avoid whole-repository dumps, recursive file-content reads, and duplicated summaries.

## Preserve existing architecture
- Determine Java, Spring Boot, build tool, modules, packages and dependencies from source before coding.
- Follow existing constructor injection, DTO mapping, exception handling, validation, logging and test conventions.
- Preserve package-by-feature, layered or hexagonal architecture already in use.
- Do not migrate Spring, Java, libraries, persistence approach or application layout without approval.
- Do not introduce a new dependency or framework without approval.
- Do not refactor unrelated modules or format unrelated files.
- Respect API compatibility, database schema compatibility and security boundaries.

## Implementation workflow
1. Determine affected domain, callers, APIs, entities, transactions, and tests.
2. For non-trivial tasks write a concise `.ai/tasks/TASK-ID/PLAN.md` before editing.
3. Prefer smallest safe change, reuse existing patterns, add/update tests.
4. Run relevant checks if available. Never report a test as passed if not executed.
5. Inspect `git diff`, check for unrequested edits, unsafe secrets, and regressions.
6. Update affected module memory and `.ai/tasks/TASK-ID/RESULT.md` only when work materially changes them.
7. Final report: files changed, behavior, tests + results, risks, docs updated.

## Backend safeguards
- Never expose credentials, personal data, private keys, or production configuration.
- Never run destructive DB commands or migrations against production.
- Require user approval for: auth/security-policy changes, schema/data migrations, public API breaking changes, dependency upgrades, infra/deployment changes, deletion, bulk rewrites.
- Validate request inputs, authorization, error handling, transaction boundaries, and sensitive logging.
- Never assume a database, JWT provider, ORM, Java version, or test framework until verified.
- Never commit generated credentials or secrets.

## Definition of done
- Requirement acceptance criteria satisfied or blockers explicitly recorded.
- Relevant tests/build/checks run when feasible, with exact commands/results reported.
- Git diff reviewed; unrelated edits excluded.
- Module docs updated with source links and verification date where applicable.

## Available workflows
- `.agents/skills/spring-onboard/SKILL.md`: inspect and index existing repository.
- `.agents/skills/spring-feature/SKILL.md`: implement feature.
- `.agents/skills/spring-bugfix/SKILL.md`: isolate and fix regression.
- `.agents/skills/spring-review/SKILL.md`: review diff and test impact.
- `.agents/skills/spring-module-memory/SKILL.md`: update changed module memory and task results.

## Initialized project boundaries
- Java 17, Maven, Spring Boot 3.5; see `.ai/DEPENDENCIES.md` and `pom.xml` before changing versions.
- Production build: `mvn clean verify`. Technical examples: `mvn -Preference clean verify`; always clean when switching profiles. Never deploy a reference artifact.
- Read `.ai/patterns/` for source-linked examples. Do not duplicate utilities or change conventions without agreement.
- Success uses typed DTOs; errors use ProblemDetail. SRS flows 01–05 are in `account`/`learning`/`review`/`match`/`telegram`; read their SUMMARY files. Question versions/results are immutable. Learning/review writes lock owner before own attempt/session. Match operations lock room; finalization then locks all member owners in sorted UUID order. Never take an existing-room lock under an owner lock. Telegram takes its module guard then owner; no other feature takes that guard and no network call runs under it. Private APIs require HS256 JWT Authorization Bearer access token (sub/email/roles; hash/expiry/revocation in DB), external JWT_SECRET required, no refresh token or session/CSRF. Exact POST Telegram webhook has its own secret chain. Leaderboard never contains private answers/account IDs/emails. Keep docs/swagger.json reproducible from the OpenAPI contract export test.
