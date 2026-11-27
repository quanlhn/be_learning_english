# DOCS-RUN-DEPLOY-001

2026-11-27. User requests repository documentation in docs/: local startup, server deployment (including feasible Cloudflare free services) and displaying docs/swagger.json as a UI. Existing Git worktree is clean. Read actual Java/Maven/config/security/OpenAPI source and current official provider docs.

- Add docs/README.md navigation/source map, LOCAL-DEVELOPMENT.md, SERVER-DEPLOYMENT.md and SWAGGER-UI.md with executable examples and source links.
- Include a static read-only docs/index.html viewer for the existing Swagger file, using the same Swagger UI version already present in Springdoc dependencies (5.34.0); no new backend dependency or API/security change. Serve over HTTP; disable API execution and external validator in the static viewer. Built-in local Swagger remains the path for authenticated Try it out.
- Explain Cloudflare Pages for static docs and Tunnel for HTTPS to an existing JVM/PostgreSQL server. Quick Tunnel is temporary; Containers is paid. No promise of a free managed JVM/database. Provide Ubuntu/systemd and named tunnel instructions as documentation only, plus cost/hostname/persistence boundaries.
- Preserve prod docs-disabled and Secure cookie settings; explain same-origin session/CSRF, localhost server URL in generated spec, reverse-proxy headers, Telegram webhook constraints, database backup/compatible rollback and standard artifact/reference isolation.
- Validate links, JSON/operation counts, viewer JavaScript syntax and local HTTP serving. Do not run paid/cloud provisioning, migrations, deployments, install packages or change production configuration. Record exact checks/results and update navigation/platform history only as relevant.
