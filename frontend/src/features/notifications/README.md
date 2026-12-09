# M6 Notifications — Sprint 1

Implements the notification bell, unread count, expandable list,
mark-as-read action, and empty state for issue #69.

## Components

- NotificationBell: atom containing the accessible bell and count badge.
- NotificationItem: molecule displaying a notification and its read action.
- NotificationPanel: displays notifications and controls the dropdown.
- NotificationCenter: owns notification state and handles marking items read.

## Data contract

Each notification contains:
- id: a unique identifier.
- title: notification text.
- read: a boolean indicating whether it has been read.

NotificationPanel receives notifications and an onMarkRead(id) callback.
NotificationCenter accepts initialNotifications to seed state when mounted.
Later changes to initialNotifications do not automatically replace that state.

## Current integration

App.jsx mounts NotificationCenter using sample notifications.
Read status is held in memory and resets when the page reloads.
Backend loading, persistence, authorization, and API error handling
are planned for Sprint 2.

## Verification

From the repository root:

npm.cmd --prefix .\frontend run test:run -- --coverage "--collectCoverageFrom=src/**/*.{js,jsx}"
npm.cmd --prefix .\frontend run build

Manual demo:
1. Open the bell and confirm the initial unread count is 2.
2. Mark an unread notification as read; the count becomes 1.
3. Confirm its title remains visible and its read button disappears.
4. Mark the remaining unread notification; the count becomes 0.
5. Close and reopen the dropdown.
