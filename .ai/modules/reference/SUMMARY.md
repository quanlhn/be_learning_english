# Reference technical example

Verified 2026-11-19, ACCOUNT-001; no Git commit. A fictitious item illustrates HTTP DTO/validation -> transactional service -> JPA repository/entity, mapping and safe errors. It is not an English-learning feature. Example endpoints now require session LEARNER and CSRF for mutation; their source/profile isolation is unchanged. Tests authenticate without disabling filters; migration checks allow main V2 plus reference V1. [Current evidence](../../tasks/ACCOUNT-001/RESULT.md).

Source roots: `src/reference/java/com/learningenglish/reference`, `src/reference/resources`; tests `src/reference-test/java/com/learningenglish/reference`. Maven `-Preference` includes these roots, Spring `reference` enables beans outside prod. Normal clean build contains none of them. Use a separate disposable database.

API: create nonblank name up to 120 characters (trim edges) and find by generated ID. Dependencies: platform error handling, Spring MVC/JPA/Validation. Test infrastructure: H2 or explicit dedicated PostgreSQL configuration. [FILES](FILES.md), [LOGIC](LOGIC.md), [history](HISTORY.md), [results](../../tasks/INIT-001/RESULT.md).
