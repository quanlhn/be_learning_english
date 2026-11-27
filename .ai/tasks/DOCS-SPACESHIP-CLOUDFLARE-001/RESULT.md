# DOCS-SPACESHIP-CLOUDFLARE-001 result

2026-11-27. Rewrote docs/SERVER-DEPLOYMENT.md around an existing Spaceship domain, Cloudflare authoritative DNS, a named Tunnel and one Ubuntu Java 17/PostgreSQL origin. The actual domain was not supplied, so all public examples use example.com with explicit substitution instructions.

- Added architecture diagram, dashboard sequence, preservation of website/email DNS, DNSSEC/DS migration, Spaceship custom nameservers and Cloudflare activation checks.
- Documented published application route, dashboard-created proxied CNAME, local HTTP versus public HTTPS, Universal SSL, Windows public checks and DNS/Tunnel troubleshooting.
- Retained production environment/systemd, secret token-file, Telegram, backups and compatible rollback. Fixed backend build working directory, explained frontend cross-origin limits and distinguished default H2 tests from PostgreSQL migration verification.
- Verified current provider steps against official Spaceship and Cloudflare documentation linked beside the relevant instructions; checked project runtime/auth examples against pom.xml, application YAML and AccountController/SecurityConfiguration.

Validation executed:

- PowerShell structural/content check: PASS for 13 relative links, 22 fenced blocks, twelve ordered deployment steps and required configuration examples.
- Confirmed GET /api/accounts/me from AccountController and JWT key section anchor from docs/AUTHENTICATION.md.
- git diff --check: PASS (only Git's existing LF-to-CRLF working-copy notice).
- Reviewed scoped diff. No application tests/build: documentation-only change. No real DNS, server, account, deployment or migration actions executed; instructions need verification in the user's environment.

Runtime/module memory remains unchanged because application behavior, API/security policy, dependencies and schema did not change.
