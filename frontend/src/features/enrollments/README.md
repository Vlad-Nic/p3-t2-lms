# M4 — Enrolment and Assessment frontend

M4 owns My Learning, enrolment actions, trainer assessment management, learner attempts and results. Course catalogue and ownership belong to M2; lesson delivery and progress belong to M3. This feature runs inside the shared React/Vite application, not a separate frontend.

## Run and test

Use Node 22 (team CI baseline) and npm. From `frontend/`:

```powershell
npm ci
npm run dev
npm run test:run -- --coverage
npm run build
```

Open http://localhost:5173. Start the Spring Boot dev backend on port 8080 first. `src/config/apiConfig.js` selects the backend (`USE_MOCK_API = false`) or standalone preview (`true`). The shared API client uses `API_BASE_URL = "/api/v1"`; Vite proxies `/api` to the backend. Mock data is not live catalogue data and is not a persistence or security guarantee. Keep live mode enabled in committed integration code. Do not commit credentials or signing secrets. No lint script is declared in the inspected package.json; do not claim a lint run.

## Structure

- `components/atoms`: Card, ProgressBar, StatusBadge.
- `components/molecules`: assessment cards, course selector, feedback/loading/empty states and headers.
- `components/organisms`: enrollment card/action, assessment form, question editor/management, attempt, details and results.
- `pages`: MyLearningPage, LearnerAssessmentsPage, LearnerAttemptHistoryPage, TrainerAssessmentsPage.
- `services`: API adapters, mock/live selection and course metadata discovery.
- `mocks`: isolated simulated enrolment and assessment services.
- `styles`: feature-scoped M4 styles.
- `tests`: component, page, service, workflow and mock tests; eight assessmentMock suites grouped by behavior. Tests may reside in responsibility-based subdirectories; preserve the actual checkout layout.

## Routes and flows

| Route | Purpose |
|---|---|
| `/courses`, `/courses/:courseId` | M2 catalogue/details; M4 enrolment action |
| `/my-learning` | Enrolled courses, history, cancellation and review entry |
| `/my-learning/:courseId/assessments` | Learner assessments and attempts |
| `/trainer/assessments` | Trainer-owned assessment management |
| `/my-learning/:courseId/content` | M3 handoff; M4 navigation implemented, route registration pending in inspected snapshot |
| `/courses/:courseId/reviews` | M5 review page; completed enrollment action |

Learner: enroll from a published course's details, confirm, open My Learning, choose an assessment, select one answer per question and submit. Display the backend score/pass result; allow eligible retakes and historical attempt details. Cancellation retains previous attempts; re-enrollment reactivates the existing row. Course titles and learner names are resolved from module metadata with ID fallbacks when unavailable. Continue learning is available for active/completed enrollments subject to M3 access rules. Assessment history is accessible from My Learning; it is not a separate registered route in the inspected snapshot.

Trainer: select an owned course from live discovery, create a draft, add questions and answer options, edit/delete draft content, publish, inspect learner results, close. New questions start with four option fields and can have two or more. Option edits use accessible icon actions. Display order is internal. Save-time validation rejects a second correct answer; clear the former correct answer before changing it. Publication additionally checks completeness. Closed assessments are read-only. If saving a question's options fails after question creation, repair the existing question rather than duplicating it.

## API boundary

`enrollmentApi.js`, `assessmentApi.js` and `courseDiscoveryApi.js` use the shared API client. The backend controls authorization and scoring. Trainer detail returns nested `{question, options}` rows; the recent M4 assessment regression patch normalizes these to flattened question fields plus `options`. Apply that patch before release; do not replace missing points with defaults. `enrollmentCourseService.js` resolves course metadata. Learner-facing questions must not expose correct answer flags. Route guards and disabled buttons are usability controls, not authorization substitutes.

See [backend M4 guide](../../../../backend/docs/M4-enrollment-assessment.md) for endpoint reference and business rules.

## Verification

`npm run test:run -- assessmentMock` runs the split mock suites. `npm run test:run -- EnrollmentCard.test.jsx MyLearningPage.test.jsx assessmentApi.test.js` covers recent navigation and data-contract changes. Use full Jest coverage and production build before merging. Live E2E: `npx playwright install chromium` after `npm ci`, then `npm run test:e2e -- m4-journeys.spec.js`. Use a disposable local seeded database and real API mode; see the shared demo guide under `docs/M4-verification.md` at repository root. Do not commit generated traces or reports containing session data.

## Remaining integration

M3 owns authenticated content access, lesson progress and invoking M4 completion synchronization. M5 owns review validation and moderation. M6 owns live notification/reporting UI; API integration was exercised by M4 E2E. Administrator assessment results are available through backend APIs, not a dedicated admin page in the inspected routes. Final integrated regression and overall coverage >95% remain release gates. See repository `docs/M4-verification.md` for evidence and open items.
