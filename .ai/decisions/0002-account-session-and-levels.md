# ADR 0002 — Account sessions and level preferences

Accepted within the user's requested SRS flow 01 implementation, ACCOUNT-001, 2026-11-19.

Use the existing Boot-managed Spring Security 6.5 line (`starter-security`, `security-test`) for same-origin browser sessions. No JWT signing keys, refresh-token schema or additional identity framework. Session identity is account UUID; form email is normalized independently. All private APIs require LEARNER; no caller-supplied owner identifiers.

Use DelegatingPasswordEncoder with PBKDF2 Spring Security v5.8 parameters (salted HMAC-SHA256, 310,000 iterations, encoded algorithm prefix). Supports long Unicode passwords without bcrypt's byte-length boundary and needs no external crypto provider. Initial input policy 8–128 characters, no trimming. No email verification/reset or roles beyond the learner use case are introduced.

Retain CSRF including login/register/logout; expose a session-backed csrf endpoint. Custom JSON authentication invokes the session strategy (change session ID and clear CSRF token), then explicitly persists SecurityContext. Sources: [Spring session persistence](https://docs.spring.io/spring-security/reference/6.5/servlet/authentication/session-management.html), [CSRF integration](https://docs.spring.io/spring-security/reference/6.5/servlet/exploits/csrf.html), [password encoding](https://docs.spring.io/spring-security/reference/6.5/features/authentication/password-storage.html). Idle timeout 30 minutes, cookie-only tracking, HttpOnly/Lax and Secure in prod. Client uses a same-origin proxy; no new CORS/CSRF exceptions.

Nullable default level distinguishes incomplete onboarding. Explicit per-area overrides are an enum map; missing entries inherit the current default. A full replacement PUT permits removal of overrides. Persist UUID account/hash/default/version and an element-collection table, both in main V2 migration. Existing reference V1 remains immutable; no production database was touched. Optimistic version prevents overlapping stale writes; it does not provide cross-request ETag/precondition semantics.

Authentication responses carry symbolic destination enums, not redirect URLs. Level-less accounts always go to SELECT_LEVEL; configured accounts default to TODAY. Telegram choice is client navigation, optional under SRS FR-01.04; Telegram integration remains flow 05. Backend does not fabricate Today progress or other flow data.

Consequences: sessions are local to a server instance and are lost on restart; CSRF must be refreshed after authentication/logout. Future hosting/scaling, password recovery, verified email, abuse controls or other access roles require their own requirements. Example APIs now run behind the real security chain and retain their prod exclusion.
