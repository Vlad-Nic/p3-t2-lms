# review-service

Owns course reviews, ratings and moderation for the LMS (module M5).

## Run locally

Needs Java 25 and a MySQL 8 database named `review_db`. IDs are UUIDs stored as `CHAR(36)`, and every table has `id`, `created_at`, `updated_at`, `created_by` and `version`.

```
$env:DB_URL = "jdbc:mysql://localhost:3306/review_db"
$env:DB_USERNAME = "review"
$env:DB_PASSWORD = "<password>"
.\mvnw.cmd spring-boot:run
```

Runs on port 8085. Swagger UI: http://localhost:8085/swagger-ui.html

## Test

```
.\mvnw.cmd clean verify
```

Tests start a real MySQL 8.4 in Docker through Testcontainers, so Docker Desktop must be running.

## Data owned

| Table | Purpose |
|---|---|
| `reviews` | One review per enrollment, rating 1 to 5, VISIBLE or HIDDEN |
| `eligibility_projection` | Local copy of completed enrollments, filled from `EnrollmentCompleted` events |
| `processed_events` | Kafka event IDs already handled, so duplicates are skipped |
