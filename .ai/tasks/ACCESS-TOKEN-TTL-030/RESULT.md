# ACCESS-TOKEN-TTL-030 — 2026-12-01

User requested 30-day access tokens because refresh tokens are not implemented.

- Changed application.yml, AccessTokenService fallback and .env.example from 1h to 30d; raised the existing validation maximum from 7 to 30 days. No schema or dependency change.
- Register/login now default to expiresIn=2592000; integration coverage checks the JWT lifetime, response expiry, persisted expiry and successful authentication. Unit coverage checks the exact 30-day expiry boundary, immediate revocation and rejected out-of-range configuration.
- Updated AUTHENTICATION.md, Swagger source/examples/export and account module memory. Exported through OpenApiContractIT with the reference profile; preserved existing JSON property order after confirming semantic equality with the export.
- Existing tokens retain their issued expiry. An explicit ACCESS_TOKEN_TTL override takes precedence; set 30d and restart when deploying. No deployment or production data migration performed.

Validation (offline, using the existing repository-local dependency cache):

```powershell
mvn -o -B -ntp '-Dmaven.repo.local=.ai/generated/m2' '-Dtest=AccessTokenTest,JwtAccessTokenCodecTest' '-Dit.test=AccountFlowIT,OpenApiContractIT' '-Dopenapi.export=docs/swagger.json' -Preference clean verify
mvn -o -B -ntp '-Dmaven.repo.local=.ai/generated/m2' '-Dtest=AccessTokenTest,JwtAccessTokenCodecTest' '-Dit.test=AccountFlowIT,OpenApiContractIT' clean verify
```

Both BUILD SUCCESS: 11 unit + 21 integration tests, zero failures/errors/skips. Final target artifact is the standard build. Focused checks only; full suite and actual PostgreSQL were not run. git diff --check passed. Logs: token-ttl-check.log and token-ttl-standard-check.log (ignored).

Initial sandbox attempts failed on the default Maven cache, then permissions on existing build/cache files. Both final commands succeeded with elevated tool execution.
