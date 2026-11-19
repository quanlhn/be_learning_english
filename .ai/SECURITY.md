# Security boundaries — verified 2026-11-19, ACCOUNT-001

[Account](modules/account/SUMMARY.md) implements SRS flow 01 with Boot-managed Spring Security. Private routes require LEARNER session; public routes are POST register/login/logout and GET CSRF, health/docs resources (docs disabled in prod). All unsafe requests retain CSRF. No HTTP Basic, form redirects, permissive CORS, JWT or refresh tokens.

Browser JSESSIONID is HttpOnly/SameSite=Lax, cookie-only, 30-minute idle timeout; Secure in prod/HTTPS. In-memory sessions expire on restart. JSON authentication rotates session ID, removes old CSRF and explicitly saves context; fetch GET /api/auth/csrf again after login/register/logout. Failures are JSON 401/403. Symbolic returnTo avoids arbitrary redirect URLs. Same-origin Angular proxy is the integration default.

Ownership is immutable UUID from principal, never request owner ID. Passwords (8–128 characters, untrimmed) use salted versioned PBKDF2. No hash/password in response DTOs or saved session principal; credential requests redact toString and are JSON write-only. Login failures are generic; duplicate registration intentionally reports a field conflict per SRS.

Secrets stay in environment variables. Web debug, Hibernate bind values and SQL exception details are suppressed in base config; never enable sensitive logs in deployed environments. Reference APIs require authentication/CSRF and retain artifact/prod isolation. No production migration/deployment was performed.

Sources: [chain](../src/main/java/com/learningenglish/account/security/SecurityConfiguration.java), [session](../src/main/java/com/learningenglish/account/security/SessionAuthenticator.java), [base](../src/main/resources/application.yml), [prod](../src/main/resources/application-prod.yml), [flow tests](../src/test/java/com/learningenglish/account/AccountFlowIT.java), [API/client](tasks/ACCOUNT-001/API.md), [ADR](decisions/0002-account-session-and-levels.md).
