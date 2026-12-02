# ADMIN-AUTHORING-001 — 2026-12-01

Implemented the requested administrator account API and guided question creation/review for all five skills in both repositories. Existing uncommitted SHADOWING-001 work was present at start and preserved. No dependency added, live DB migrated, admin bootstrapped, deployment performed, commit made or remote service called by this task.

## Behavior and source boundaries

- AccountRole/account_role persist LEARNER and ADMIN. V12 seeds existing accounts as LEARNER. Public registration ignores attempted role elevation; admins always also have LEARNER. JWT snapshots allow exactly the two supported role sets; authorization resolves current roles from DB on every authenticated request.
- POST /api/admin/accounts requires an existing ADMIN and creates another admin without signing the creator into that account. Default-disabled POST /api/auth/admin/bootstrap requires a separate >=32-character server secret; constant-time comparison, singleton guard and existing-admin check serialize first-admin creation. Password DTO stays write-only/redacted. No default credential or public admin signup form.
- V13 adds authoring families, drafts/audit/media/lesson tables plus learner_visible lifecycle. Fifteen skill templates, vocabulary English/Vietnamese lookup with literal wildcard escaping, same-POS distractor suggestions, partial private drafts, complete preview/submit validation, optimistic review, reject/edit/resubmit and append-only revisions/copies.
- Approval creates a new immutable question version through Learning-owned AdminContentPublisher; it remains hidden from learner selection until placed in a published lesson. Lesson builder enforces approved questions of one skill/level, unique ordered members and immutable published lessons. Existing pinned versions/results and CLI content remain compatible. Choice options shuffle at publication while preserving IDs/answer keys.
- Audio uses the existing PostgreSQL bytea model store through a trusted shadowing boundary, with private admin preview and authenticated learner Blob playback after publication. Model upload is bounded at 300s/10 MiB; learner recording limits remain 30s/2 MiB. Telegram does not select private audio it cannot download; no audio is made public to bypass authorization.
- Added/updated guide, .env.example, README/navigation, AUTHENTICATION.md, Swagger and module/security notes. Guide: [ADMIN-AUTHORING](../../../docs/ADMIN-AUTHORING.md).

## Validation

Used installed Maven/Java and existing .ai/generated/m2 cache. Commands ran with elevated tool execution for access to existing build/cache files:

```powershell
mvn -o -B -ntp '-Dmaven.repo.local=.ai/generated/m2' '-Dtest=AccountServiceTest,JwtAccessTokenCodecTest' '-Dit.test=AdminBootstrapIT,AdminAuthoringFlowIT,AccountFlowIT,OpenApiContractIT' '-Dopenapi.export=docs/swagger.json' -Preference clean verify
mvn -o -B -ntp '-Dmaven.repo.local=.ai/generated/m2' clean verify
# Final documentation/example refresh after the full suite:
mvn -o -B -ntp '-Dmaven.repo.local=.ai/generated/m2' '-Dtest=JwtAccessTokenCodecTest' '-Dit.test=OpenApiContractIT' '-Dopenapi.export=docs/swagger.json' -Preference clean verify
# Restore a deployable standard artifact after reference export:
mvn -o -B -ntp '-Dmaven.repo.local=.ai/generated/m2' -DskipTests clean package
```

All completed BUILD SUCCESS. Full standard suite: **193 tests = 77 unit + 116 integration**, zero failures/errors/skips. Final documentation contract/JWT run: 8 unit + 1 integration passed. Final package inspection confirms V12/V13 and no reference classes. git diff --check passed. Logs: admin-focused.log, admin-standard.log, admin-openapi.log, admin-standard-package.log (ignored).

New integration coverage verifies learner/anonymous denial, public role injection rejection, current-role revocation despite an old admin JWT, administrator creation/login, disabled bootstrap, wrong secret and concurrent first-admin creation, all 15 templates, learner-hidden answer/transcript and unpublished media, publication lifecycle, immutable revisions, optimistic write conflicts, reject/resubmit/audit, concurrent review replay, lesson membership validation, invalid WAV and English/Vietnamese/literal-wildcard dictionary search. Existing account/learning/review/match/Telegram/shadowing suites passed.

An initial compile failed due to an unqualified FetchType import; corrected before the passing checks. No unresolved test failures.

## Deployment scope and limits

Tests use H2 PostgreSQL mode; no live PostgreSQL migration/bootstrap or real browser/audio end-to-end was performed. Existing CLI-created content is not automatically adopted into admin drafts or approved in bulk. Distractor/form suggestions use local catalog data, not generative AI; admins still review linguistic accuracy and source licensing. Bootstrap secret must be configured privately for first use, then removed. Next deployment steps are V12/V13 migration, guarded first admin creation and a live admin→learner smoke test.

Final artifact is standard; publication/network/production approval was not requested or performed.
