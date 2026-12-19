# Enrollment and Assessment Service (Module 4)

Standalone Spring Boot service with assessment APIs, JWT security and messaging persistence.

## Requirements

Java 25, Maven, Docker Desktop running. Follows ADR 0001 (MySQL 8.4,
UUIDs stored as CHAR(36), per-service Flyway, UTC, no shared DB access).

From this directory, run:

```powershell
mvn clean verify
```

The tests automatically start an isolated MySQL 8.4 container and apply the
Flyway migrations. No local database or credentials are required for tests.
Both line and branch JaCoCo gates are 95%; the bootstrap main method is
excluded from the gate, matching course-service. The report is under
`target/site/jacoco/index.html`.

To run the service outside tests, provision a separate MySQL 8.4 database
named `enrollment_assessment_db` and a dedicated user, then set DB_URL, DB_USERNAME and
DB_PASSWORD locally (do not commit credentials). The default port is 8084
unless PORT is set. Health and readiness are at /actuator/health and
/actuator/health/readiness.

For local runs outside Docker, with identity-service reachable at localhost:8081,
set the JWKS URL before launching the service (PowerShell):

```powershell
$env:JWT_ISSUER = "lms-identity-service"
$env:JWKS_URI = "http://localhost:8081/.well-known/jwks.json"
```

Inside Docker Compose the default JWKS URI uses the identity-service DNS name.
The issuer stays the same in both environments.

The outbox publication attempt limit is configured with
`OUTBOX_MAX_ATTEMPTS` (default 4: initial send plus three retries). Once
exhausted, events are retained as FAILED for investigation and excluded from
the pending-event scan. Runtime publishing and listener retries are not yet
implemented.

## Baseline schema decisions

- `enrollments`, `assessments`, `questions`, `attempts` are the four core
  tables. Foreign keys only connect local tables.
- The generated `live_slot` column implements the design's partial unique
  constraint in MySQL. Pending, confirmed and completed enrollments occupy
  the unique learner/course slot; rejected and cancelled ones do not.
- Questions and attempts store JSON arrays (MySQL JSON instead of PostgreSQL
  JSONB). Exact payload shape and validation will be defined as entities and
  DTOs migrate.
- Retained CANCELLED, CLOSED, descriptions, question points, maximum scores
  and assessment/question soft deletion to support existing Project 2
  behaviors. Question status DRAFT/APPROVED supports later AI review.
- V2 adds outbox and processed_events; V3 adds the FAILED outbox status.
  Saga state and runtime messaging integration follow in later migrations and batches.
- Never edit a merged migration; add a new numbered migration instead.

The original backend/ and frontend/ are untouched.
