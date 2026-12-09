# Module 5: Reviews & Learner Feedback frontend

Structure only: screens and review APIs have not been implemented.

Use React/Vite and the existing JavaScript convention (.jsx/.js).
Follow Atomic Design within this feature:

- Shared atoms: reuse src/components/atoms (Button, Input, Badge, Icon).
- Molecules: RatingStars, RatingInput, ReviewTextField, ModerationStatusBadge.
- Organisms: ReviewForm, ReviewCard, ReviewList, CourseRatingSummary, ReviewModerationTable.
- Templates: reuse shared layouts; add ReviewModerationLayout only if needed.
- Pages: CourseReviewsPage, WriteReviewPage, ReviewModerationPage.
- Services: reviewApi.js, using the shared API client and VITE_API_BASE_URL.
- Types: review.types.js can hold JSDoc contracts; do not introduce TypeScript without team agreement.
- Mocks: clearly identified Sprint 1 fixtures, not silent production fallbacks.
- Tests: component, service and role-aware page tests; configure Jest with M1.

Pages own data fetching and pass data down. Atoms are stateless.
Ratings (1–5), written reviews, the course rating summary and admin moderation
(approve/hide) belong here. Only learners with a completed enrolment can review,
and only once per enrolment; enrolment and completion data come from M4 and M3.
UI eligibility checks do not replace backend JWT/RBAC and eligibility rules.

Add tests alongside implementation using TDD; overall coverage must exceed 95%.
Do not add empty .jsx files or imports for components that do not exist.
