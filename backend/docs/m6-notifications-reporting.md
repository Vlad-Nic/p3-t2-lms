# M6 notifications and reporting

## API

| Endpoint | Access | Behaviour |
| --- | --- | --- |
| `GET /api/v1/notifications` | Signed-in user | Lists the caller's active notifications, newest first. Each item contains `id`, `title`, and `read`. |
| `PATCH /api/v1/notifications/{id}/read` | Notification recipient | Returns `204` for an owned notification, including one already read. Missing, inactive, and other users' notifications return `404`. |
| `GET /api/v1/admin/reports/summary` | `ADMIN` | Returns `totalUsers`, `totalCourses`, `totalEnrolments`, and `totalCompletions`. Signed-in users without the admin role receive `403`. |

Unauthenticated requests receive `401`. The endpoints appear in the shared SpringDoc OpenAPI definition.

## Data and module boundaries

The identity and enrolment modules own their count queries. Reporting counts active users, active enrolments, and active enrolments with status `COMPLETED`.

`EnrollmentService` publishes `EnrollmentConfirmed` after saving a new or reactivated enrolment. The notification service writes an unread confirmation for that learner in the same transaction. A duplicate active enrolment creates no notification.

Assessment-result and course-publish notifications depend on their source workflows. The course catalog migration is currently a placeholder. The summary returns `0` for courses until the course module supplies a `CourseStatistics` implementation.

## Verification

Run the backend suite and generate coverage from `backend`.

    .\mvnw.cmd "-Dspring.profiles.active=test" clean test jacoco:report

`NotificationControllerTest` covers login, ownership, and mark-read. `EnrollmentNotificationTest` covers successful and duplicate enrolment. `AdminReportControllerTest` covers anonymous, learner, and admin access. `NotificationReportingServiceTest` checks the service outcomes and count mapping.
