# Project overview — verified 2026-11-19

be-learning-english, com.learningenglish: Java 17/Maven/Boot 3.5.16 modular monolith, package by feature. [pom](../pom.xml), [entry](../src/main/java/com/learningenglish/LearningEnglishApplication.java), [config](../src/main/resources/application.yml).

SRS flow 01 implemented: email/password registration/login/logout, secured own profile, B1/B2/C1/C2 default/per-area preferences. [Account memory](modules/account/SUMMARY.md), [API](tasks/ACCOUNT-001/API.md), [evidence](tasks/ACCOUNT-001/RESULT.md). Other flows and Angular screens are outside this backend task.

Spring Security owns session/CSRF/password encoding. PostgreSQL/JPA/Flyway persist accounts/preferences; H2 is test-only. Health and local/dev OpenAPI available, production docs disabled. shared.error handles generic validation; account advice handles domain/auth errors.

Standard artifact excludes reference; Maven reference includes example roots, Spring reference activates beans outside prod. Always clean when switching profiles. Runtime requires DB_*, tests use H2 or explicit TEST_DB_*. No deployment/provisioning/production migration.

Observed tools: Maven 3.9.16/JDK 17.0.12, PATH Java 25.0.1, Python 3.11.9 via explicit executable. No Git repository/commit; PostgreSQL localhost:5432 unavailable. [Bootstrap history](tasks/INIT-001/RESULT.md).
