# M6 Notifications

## Bell (every signed-in page)

NotificationCenter loads `GET /api/v1/notifications?page=0&size=20` when the
app starts and again each time the bell opens. The service returns a page
(`{ content, page, size, totalElements, totalPages }`), newest first. A response
that is not a page shows the load error instead of an empty list.

Each notification has `id` (UUID), `type`, `title`, `body`, `read`, `readAt`
and `createdAt`. NotificationItem shows the title, body and time.

Mark as read calls `PATCH /api/v1/notifications/{id}/read`. Duplicate clicks
are blocked while a save is in flight, a failed save keeps the item unread,
and a refresh that started before a save does not undo it.

## Notification settings (`/notifications/preferences`)

NotificationPreferencesPage loads `GET /api/v1/notifications/preferences`
(every type, default on) and saves each checkbox change with
`PUT /api/v1/notifications/preferences` sending only that type, for example
`{ "REVIEW_POSTED": false }`. The list is locked while a change saves, and a
failed save keeps the previous value.

## Files

- `services/notificationApi.js`: every M6 endpoint the frontend calls.
- `notificationTypes.js`: notification types with labels, shared with the admin dashboard.
- `NotificationCenter.jsx`, `NotificationPanel.jsx`, `components/`: the bell.
- `pages/NotificationPreferencesPage.jsx`: the settings page.

## Verification

    npm.cmd --prefix .\frontend run test:run
    npm.cmd --prefix .\frontend run build

Manual check against `docker compose up`:
1. Enroll a learner. The bell shows "Enrollment confirmed" with its body.
2. Mark it read. The count drops and stays dropped after reopening the bell.
3. Turn off "Assessment graded" in Notification settings, pass an assessment,
   and confirm no new notification arrives.
