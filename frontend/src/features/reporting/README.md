# M6 Reporting — Sprint 1

Frontend implementation for issue #70.

## Integration and access

App.jsx uses M1's login and tab-scoped session.
The dashboard is displayed only when user.roles is an array containing ADMIN.
Missing or malformed roles do not grant dashboard visibility.

The visibility check currently lives in App.jsx.
Mount AdminDashboardPage inside an administrator-authorized view.

Notifications are available to signed-in users.

## Component contract

AdminDashboardPage accepts:
- summary: an object containing the four counts below.
- isLoading: displays a loading message when true.
- error: a truthy value displays the unavailable message.

Required summary fields:
- totalUsers
- totalCourses
- totalEnrolments
- totalCompletions

All counts must be nonnegative safe integers. Zero is valid.
Missing, incomplete, or invalid data displays an unavailable message.
Loading and error states hide the metric cards.

MetricCard displays one labelled count.

## Data ownership

App.jsx supplies fixed sample totals: 120 users, 18 courses,
240 enrolments, and 86 completions.

Live reporting data and server-side administrator authorization
are planned for Sprint 2. The frontend does not access databases
or repositories belonging to other modules.

## Verification

From the repository root:

    npm.cmd --prefix .\frontend run test:run -- --coverage "--collectCoverageFrom=src/**/*.{js,jsx}"
    npm.cmd --prefix .\frontend run build

Manual demo:
1. Log in as an administrator and confirm all four metrics appear.
2. Log out and confirm the login screen appears.
3. Log in as a learner and confirm administrator metrics are absent.
4. Confirm notifications work for both signed-in users.
5. Narrow the browser and confirm the cards stack.


## Learner completion summary (#71)

On `/dashboard`, signed-in learners see their enrolled courses, completed
courses, and completion rate rounded to the nearest whole percent.

The Sprint 1 preview looks up sample totals by learner ID. The demo learner
sees 8 enrolled and 6 completed (75%). Other learners see zero counts and an
empty-state message. The widget also handles loading, missing data, and invalid
totals.
