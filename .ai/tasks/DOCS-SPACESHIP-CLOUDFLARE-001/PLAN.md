# DOCS-SPACESHIP-CLOUDFLARE-001

2026-11-27. Rewrite docs/SERVER-DEPLOYMENT.md in Vietnamese for a domain already purchased at Spaceship, Cloudflare authoritative DNS and a named Tunnel to one Ubuntu/JAR/PostgreSQL server.

- Verify current provider instructions against official Cloudflare and Spaceship documentation and keep runtime examples consistent with pom.xml, application configuration and security source.
- Explain registrar versus DNS versus runtime, preserve existing DNS/email records, handle DNSSEC before nameserver changes, and verify zone activation before publishing api.example.com.
- Keep operational instructions for build, environment secrets, systemd, token-file connector, HTTPS checks, Telegram, upgrade/backup and compatible rollback. Use example.com because the actual domain was not supplied.
- Only edit documentation; do not provision services, change live DNS, deploy, install software, run migrations or alter backend/frontend code.
- Validate relative links, Markdown fences, documented configuration/paths, and git diff. Record results; application tests are unnecessary for documentation-only changes.
