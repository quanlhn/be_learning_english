# DOCS-WINDOWS-SERVER-001 result

2026-11-28. Added docs/WINDOWS-SERVER.md for native Windows hosting at api.quanlhn.com; linked it from SERVER-DEPLOYMENT.md and docs/README.md. Updated the deployment intro with the now-known domain and repaired the existing README Quick Tunnel anchor.

The guide covers a dedicated PostgreSQL database, standard JAR build, explicit JDK 17 selection, prod/loopback env, a persistent DPAPI-protected JWT key, interactive cloudflared token environment, named Tunnel route, public health checks and manual restart/power behavior. Ubuntu instructions remain available. Runtime, dependencies, API and database schema are unchanged.

Read-only environment evidence:

- PostgreSQL 18 is installed; postgresql-x64-18 service is Running with Automatic startup.
- java on default PATH reports 25.0.1; JAVA_HOME points to the existing C:\Program Files\Java\jdk-17. Maven reports Java 17.0.12 and Maven 3.9.16.
- mvnw.cmd -version fails with Cannot index into a null array; documented using the already-working installed mvn without changing the wrapper.
- winget is on PATH; cloudflared was not found on PATH. This does not prove it is absent from every installation location.

Validation:

- PASS: PowerShell parser checked 12 embedded PowerShell blocks across WINDOWS-SERVER.md, SERVER-DEPLOYMENT.md and docs/README.md.
- PASS: 55 relative links and their heading anchors checked across those documents.
- PASS: git diff --check; only working-copy LF/CRLF notices.
- Reviewed new documentation and scoped diff. Official Cloudflare, Microsoft and PostgreSQL sources are linked at relevant steps.

No application tests/build were run for documentation changes. No software installed, secrets requested/read, keys created, database modified, live service started, power settings changed or DNS configured. Real startup/public connectivity remain user-executed steps requiring the database password and account-specific tunnel token. Module runtime memory does not need modification.
