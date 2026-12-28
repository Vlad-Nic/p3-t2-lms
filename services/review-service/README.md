# review-service

Owns course reviews, ratings and moderation for the LMS (module M5).

## Run locally

Needs Java 25, a MySQL 8 database named `review_db` and its own database user (ADR 0001: no `root` default). IDs are UUIDs stored as `CHAR(36)`, and every table has `id`, `created_at`, `updated_at`, `created_by` and `version`.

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

## API

All paths go through the gateway under `/api/v1`. Swagger UI lists every endpoint.

| Method and path | Who | Result |
|---|---|---|
| `POST /api/v1/enrollments/{enrollmentId}/reviews` | Learner who owns the enrollment | 201 with the review. 403 if not eligible or not the owner, 409 if the enrollment already has a review |
| `GET /api/v1/enrollments/{enrollmentId}/review` | Learner who owns the enrollment | The learner's own review, VISIBLE or HIDDEN. 404 if none, 403 for another learner |
| `GET /api/v1/courses/{courseId}/reviews` | Any authenticated user | VISIBLE reviews, paged with `page`, `size` and `sort` (default 20, newest first) |
| `GET /api/v1/courses/{courseId}/rating` | Any authenticated user | Average rating and count of VISIBLE reviews. An unknown course returns 0 |
| `GET /api/v1/admin/reviews` | ADMIN | Every review, VISIBLE and HIDDEN, for the moderation page. Optional `status=VISIBLE` or `status=HIDDEN`; paged with `page`, `size` and `sort` (default 20, newest first). An unknown status is 400 `INVALID_PARAMETER` |
| `PATCH /api/v1/admin/reviews/{reviewId}/moderation` | ADMIN | Sets VISIBLE or HIDDEN and records who moderated it. 404 if the review does not exist |

`GET /enrollments/{enrollmentId}/review` is an addition to the design doc's API table (section 4.8). It lets the frontend show a learner their own review, including one an admin has hidden.

Errors use the design doc's error body: `timestamp`, `status`, `code`, `message`, `path`, `traceId`, `fieldErrors`.

Every `/api/**` call needs the identity-service access token (`Authorization: Bearer ...`), which the gateway passes through. The service checks it against identity's JWKS (`JWKS_URI`): RS256 signature, issuer `JWT_ISSUER`, audience `lms-api`, not expired, `status` ACTIVE, `roles` from ADMIN/TRAINER/LEARNER, and a UUID `sub`, which is used as the caller's user id. Roles are enforced with `@PreAuthorize`. A missing or invalid token gets 401 `UNAUTHENTICATED`; the wrong role gets 403 `FORBIDDEN`, both in the usual `ApiError` shape.

`/actuator/health/**` and `/actuator/prometheus` stay open inside the Docker network for healthchecks and Prometheus; the services are not published to the host.

## Messaging

review-service consumes `EnrollmentCompleted` from `lms.enrollment.events` (key `learnerId`, MSG-001 envelope, `schemaVersion` 1) and writes one `eligibility_projection` row per enrollment. That row is what lets a learner post a review.

- Other event types on the topic are ignored.
- Each event is claimed in `processed_events` (consumer `review-eligibility`), so redelivery does nothing; a second event for the same enrollment is also skipped.
- Transient failures retry 3 times, then go to `lms.enrollment.events.DLT`. Malformed or contract-breaking events go straight to the DLT.
- The listener is off unless `ENROLLMENT_EVENTS_ENABLED=true` (set in `infra/docker-compose.yml`). Broker address: `KAFKA_BOOTSTRAP_SERVERS` (default `localhost:9092`).

### Publishes `ReviewCreated`

Creating a review writes a `ReviewCreated` event to the `outbox` table in the same transaction. A scheduled relay (every `OUTBOX_POLL_DELAY_MS`, default 1 s) locks each due row, sends it to `lms.review.events` keyed by `courseId`, waits for the broker ack, and marks it `SENT`. Failed sends retry after `OUTBOX_RETRY_DELAY_MS` and become `FAILED` after `OUTBOX_MAX_ATTEMPTS` (default 4). Turn the relay off with `OUTBOX_ENABLED=false`.

Payload: `reviewId`, `courseId`, `enrollmentId`, `learnerId`, `rating`, `createdAt`.

## Data owned

| Table | Purpose |
|---|---|
| `reviews` | One review per enrollment, rating 1 to 5, VISIBLE or HIDDEN |
| `eligibility_projection` | Local copy of completed enrollments, filled from `EnrollmentCompleted` events |
| `processed_events` | Kafka event IDs already handled, so duplicates are skipped |
