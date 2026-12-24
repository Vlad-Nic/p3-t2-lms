# M5 Reviews frontend

Calls review-service through the gateway. Every call is in `services/reviewApi.js`.

## Course reviews (`/courses/:courseId/reviews`)

- Rating summary: `GET /api/v1/courses/{id}/rating` (`averageRating`, `reviewCount`, VISIBLE reviews only).
- Review list: `GET /api/v1/courses/{id}/reviews?page=&size=10`. The service returns a page
  (`{ content, page, size, totalElements, totalPages }`), newest first. "Show more reviews"
  loads the next page and skips any review already shown.
- Learner panel: finds the learner's enrollment for the course with `GET /api/v1/enrollments`
  (normalised by M4's `normalizeEnrollment`, so `id` is the `enrollmentId`). A COMPLETED
  enrollment loads `GET /api/v1/enrollments/{id}/review`; a 404 means no review yet, so the form shows.
- Review form: `POST /api/v1/enrollments/{id}/reviews` with `{ rating, comment }` (1 to 5, comment
  up to 2000 characters or null). Reviews are VISIBLE as soon as they are posted.

The course details page shows the rating summary with a link to the reviews page, and My learning
links to it from a completed course.

## Review moderation (`/admin/reviews`, ADMIN)

- List: `GET /api/v1/admin/reviews?status=&page=&size=10`, filtered by All, Visible or Hidden.
- Course names: `GET /api/v1/courses/{id}` once per course. If it fails, the item shows a short course id.
- Hide / Show again: `PATCH /api/v1/admin/reviews/{id}/moderation` with `{ "status": "HIDDEN" }` or
  `{ "status": "VISIBLE" }`. The item updates in place; under a status filter it leaves the list once it
  no longer matches. One update runs at a time.

Learners are shown by a short id; P3 has no learner-name lookup an admin page can use per review.

## Verification

    npm.cmd --prefix .\frontend run test:run
    npm.cmd --prefix .\frontend run build

Manual check against `docker compose up`: complete a course as a learner, post a review, see it in the
list and in the rating; as an admin, hide it and confirm it disappears from the course page and the
average; show it again.
