# M6 Reporting

## Admin dashboard (`/admin`)

AdminDashboardRoute loads `GET /api/v1/admin/reports/summary` from
notification-reporting-service through the gateway. The route is limited to
ADMIN in `src/config/navigation.js`, and the service checks the role again.

The summary has this shape:

    {
      "totalNotifications": 120,
      "unreadNotifications": 34,
      "notificationsByType": { "ENROLLMENT_CONFIRMED": 52, "REVIEW_POSTED": 18 }
    }

The route also loads two platform totals, each with `size=1` so only the total
is read:

- Users: `totalItems` from `GET /api/v1/admin/users?page=0&size=1` (identity-service)
- Courses: `totalElements` from `GET /api/v1/courses/manage?page=0&size=1` (course-service)

If one of these fails or returns no valid total, only that card shows
"Unavailable". The rest of the dashboard still loads. The dashboard as a whole
fails only when the M6 summary fails.

AdminDashboardPage shows the platform totals, three notification totals (sent, unread, read), and one card per
notification type. A type missing from `notificationsByType` shows 0. Missing,
negative, non-integer, or inconsistent counts (unread above sent) show the
unavailable message instead of cards. Type labels come from
`features/notifications/notificationTypes.js`.

With `USE_MOCK_API`, the page uses `mocks/previewSummary.js`.

## Learner completion summary (`/dashboard`)

Learners see enrolled courses, completed courses, and completion rate.
DashboardPage builds the counts from `GET /api/v1/enrollments`: CONFIRMED and
COMPLETED enrollments count as enrolled, COMPLETED as completed. PENDING,
REJECTED and CANCELLED are ignored.

## Verification

    npm.cmd --prefix .\frontend run test:run
    npm.cmd --prefix .\frontend run build

Manual check against `docker compose up`:
1. Log in as an admin and open Admin. The totals match the notification rows.
2. Log in as a learner and confirm Admin is not in the nav and `/admin` shows 403.
