# DOCS-WINDOWS-SERVER-001

2026-11-28. Add a native Windows hosting path for the user's existing PC and api.quanlhn.com, keeping the Ubuntu alternative.

- Read runtime config and existing deployment/local instructions; inspect only installed tool versions and PostgreSQL service state, without credentials or database changes.
- Add Windows deployment instructions covering dedicated PostgreSQL database, standard JAR build, persistent user-protected JWT key, prod loopback configuration, cloudflared token via prompt, dashboard route and health checks.
- Keep the first setup interactive with two terminals; document power/restart behavior and avoid suggesting that connector auto-start alone starts Java. Do not change the user's OS settings, install packages, create live DNS or execute migrations.
- Validate embedded PowerShell syntax, relative links/anchors and scoped git diff. Do not run application tests for documentation-only changes.
