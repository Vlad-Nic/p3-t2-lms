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

## Security

Every `/api/**` call needs the identity-service access token (`Authorization: Bearer ...`), passed through by the gateway. It is checked against identity's JWKS (`JWKS_URI`): RS256, issuer `JWT_ISSUER`, audience `lms-api`, not expired, `status` ACTIVE, known `roles`, UUID `sub`. The `sub` is the caller: `GET /notifications`, `GET /notifications/unread-count` and `PATCH /notifications/{id}/read` only touch the caller's own notifications, and `GET /admin/reports/summary` needs ADMIN. Missing or invalid token: 401 `UNAUTHENTICATED`; wrong role: 403 `FORBIDDEN`. `/actuator/health/**` and `/actuator/prometheus` stay open inside the Docker network.

## Unread count

`GET /api/v1/notifications/unread-count` returns `{"unread": 27}`: every unread notification the caller has, not just the ones on the current page. The frontend bell uses it for its badge.

## Events consumed (P3-NT-002)

One Kafka listener reads `lms.enrollment.events`, `lms.assessment.events`, `lms.course.events` and `lms.review.events` (MSG-001 envelope, `schemaVersion` 1). It is off unless `NOTIFICATION_EVENTS_ENABLED=true`, which `infra/docker-compose.yml` sets.

| Event | Notification |
|---|---|
| `EnrollmentConfirmed` | ENROLLMENT_CONFIRMED to the learner; also records the learner as enrolled in the course |
| `EnrollmentRejected` | ENROLLMENT_REJECTED to the learner, with the reason if given |
| `AssessmentGraded` | ASSESSMENT_GRADED to the learner, with `score` and `passed` if given |
| `CoursePublished` | none; stores the course's trainer and title |
| `CourseArchived` | COURSE_ARCHIVED to the trainer and every learner enrolled in the course |
| `ReviewCreated` | REVIEW_POSTED to the course's trainer (from `CoursePublished`); skipped if the course is unknown |

Other event types are ignored. Each event is claimed in `processed_events` (consumer `notification-events`) and notifications are unique per event and recipient, so redelivery creates nothing new. Transient failures retry 3 times, then go to `<topic>.DLT`; malformed events go straight to the DLT.

## Notification preferences (P3-NT-003)

Each user can turn notification types off. Every type is on until the user changes it.

- `GET /api/v1/notifications/preferences` returns every type, e.g. `{"ENROLLMENT_CONFIRMED": true, "REVIEW_POSTED": false, ...}`
- `PUT /api/v1/notifications/preferences` with only the types to change, e.g. `{"REVIEW_POSTED": false}`; an unknown type or a non-boolean value is 400 `INVALID_PREFERENCE`

The event consumers check the recipient's preference before creating a notification, so a turned-off type is simply skipped (the event is still marked processed).

## Data owned

| Table | Purpose |
|---|---|
| `notifications` | In-app notifications. One per source event per recipient, so one event can notify many learners. Types: ENROLLMENT_CONFIRMED, ENROLLMENT_REJECTED, ASSESSMENT_GRADED, COURSE_ARCHIVED, REVIEW_POSTED |
| `processed_events` | Kafka event IDs already handled per consumer, so duplicates are skipped |
| `report_snapshots` | Stored admin metrics as JSON, by metric name and capture time |
