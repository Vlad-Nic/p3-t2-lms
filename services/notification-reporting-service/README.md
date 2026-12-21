# notification-reporting-service

Owns learner notifications and the admin dashboard metrics for the LMS (module M6).

## Run locally

Needs Java 25, a MySQL 8 database named `notification_db` and its own database user (ADR 0001: no `root` default). IDs are UUIDs stored as `CHAR(36)`, and every table has `id`, `created_at`, `updated_at`, `created_by` and `version`.

```
$env:DB_URL = "jdbc:mysql://localhost:3306/notification_db"
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "<password>"
.\mvnw.cmd spring-boot:run
```

Runs on port 8086. Swagger UI: http://localhost:8086/swagger-ui.html

## Test

```
.\mvnw.cmd clean verify
```

Tests start a real MySQL 8.4 in Docker through Testcontainers, so Docker Desktop must be running.

## Data owned

| Table | Purpose |
|---|---|
| `notifications` | In-app notifications. One per source event per recipient, so one event can notify many learners. Types: ENROLLMENT_CONFIRMED, ENROLLMENT_REJECTED, ASSESSMENT_GRADED, COURSE_ARCHIVED, REVIEW_POSTED |
| `processed_events` | Kafka event IDs already handled per consumer, so duplicates are skipped |
| `report_snapshots` | Stored admin metrics as JSON, by metric name and capture time |
