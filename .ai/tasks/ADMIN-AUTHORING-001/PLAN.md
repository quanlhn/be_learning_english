# ADMIN-AUTHORING-001

User authorizes role-based admin accounts and guided creation/review of questions across all five skills in both repositories. Preserve existing uncommitted shadowing work. No new dependencies, live DB migrations, deployment or automatic administrator creation.

1. Persist LEARNER/ADMIN roles; preserve learner JWT compatibility while resolving current authorization from DB. Add admin-only account creation and default-disabled first-admin bootstrap protected by a separate server secret and serialized one-time guard.
2. Add versioned drafts, review audit, immutable approved question publication, audio upload and lesson assembly/publication through Learning-owned boundaries.
3. Provide skill-specific templates, local vocabulary search and deterministic distractor suggestions; validate all grading rules on BE. Drafts/rejections stay private; approval never rewrites a published question.
4. Build admin-only Angular routes/menu, guided forms/search/autofill/preview, review queue, lesson builder and admin-account form.
5. Verify learner denial, privilege escalation/revocation, bootstrap, draft transitions/concurrency, every skill/type, publication and answer/transcript privacy. Run focused/full checks, refresh Swagger and module notes.
