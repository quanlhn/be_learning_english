# Project overview — verified 2026-11-19

Current verification 2026-11-20, TELEGRAM-001: flow 05 implemented in [telegram](modules/telegram/SUMMARY.md), optional/default disabled. Has private link, weekly schedules, durable send/grade/history and secret webhook; H2 + mocked provider/native HTTP tests. [Guide](../docs/TELEGRAM-SETUP.md), [all-API Swagger](../docs/swagger.json), [current results](tasks/TELEGRAM-001/RESULT.md). Angular rendering and real curriculum/provider provisioning remain external inputs; no new dependency or production deployment.

be-learning-english, com.learningenglish: Java 17/Maven/Boot 3.5.16 modular monolith, package by feature. [pom](../pom.xml), [entry](../src/main/java/com/learningenglish/LearningEnglishApplication.java), [config](../src/main/resources/application.yml).

SRS flow 01: email/password sessions, own profile and levels; [account](modules/account/SUMMARY.md). Flow 02: catalog/attempts, seven deterministic interactions, pinned versions, resumable/idempotent answers and results; [learning](modules/learning/SUMMARY.md). Flow 03: due queue, source history, variant review sessions, hints and configurable scheduling; [review](modules/review/SUMMARY.md). Flow 04: invite rooms, readiness, shared server deadlines, ranking and own mistakes; [match](modules/match/SUMMARY.md), [API](tasks/REVIEW-MATCH-001/API.md), [current evidence](tasks/REVIEW-MATCH-001/RESULT.md). Telegram bot flow 05 and Angular screens remain separate scope.

Spring Security owns session/CSRF/password encoding. PostgreSQL/JPA/Flyway persist accounts, learning and review inbox; H2 is test-only. No dependencies were added for learning. Health/local docs available, prod docs disabled. Private question JSON is never returned before submission; responses use explicit DTOs. No production curriculum is seeded; reviewed content/media are author inputs, with optional offline local/test examples.

Standard artifact excludes reference; Maven reference includes example roots, Spring reference activates beans outside prod. Always clean when switching profiles. Runtime requires DB_*, tests use H2 or explicit TEST_DB_*. No deployment/provisioning/production migration.

Observed tools: Maven 3.9.16/JDK 17.0.12, PATH Java 25.0.1, Python 3.11.9 via explicit executable. Git exists; prior uncommitted flow 02 changes preserved, no task commit. PostgreSQL localhost:5432 unavailable and TEST_DB_URL unset. [Bootstrap history](tasks/INIT-001/RESULT.md).
