# P3 end-to-end tests (P3-TST-002)

Two Playwright suites run against the full Compose stack (`infra/docker-compose.yml`, started with the dev seed data).

**`journeys.api.spec.js`** walks the six journeys through the gateway (`http://localhost:8080`), in order, as the seeded trainer and learner:

1. A new user registers and logs in
2. The trainer creates a course with a module and lesson, publishes it, and a learner can see it
3. The learner enrolls and the saga confirms it (polls until `CONFIRMED`)
4. The trainer adds and publishes an assessment; the learner passes it and completes the lesson, and the enrollment becomes `COMPLETED`
5. The learner reviews the completed course and the rating shows it
6. The learner gets `ENROLLMENT_CONFIRMED` and `ASSESSMENT_GRADED` notifications and the trainer gets `REVIEW_POSTED`

**Known blocker:** content-service never inserts into its `course_ref` table (it has no `CoursePublished` consumer), so modules and lessons cannot be created in the Compose stack, and without a completed lesson an enrollment never reaches `COMPLETED` or becomes reviewable. Steps 2b, 4b and 5, and the trainer's `REVIEW_POSTED` check, are marked `fixme` until that is fixed; run with `E2E_CONTENT_READY=true` to include them.

The journeys call the API directly because the React app is still the P2 build and has not been moved to the new services yet. They exercise every service, Kafka and the saga end to end.

**`accessibility.spec.js`** runs axe (WCAG 2 A/AA) on five pages that render without a login: login, register, home, forbidden and not found. Serious or critical violations fail the test.

Run from `frontend/` with the stack up:

```powershell
npm install
npx playwright install chromium
npm run test:e2e:p3
```

Optional: `E2E_API_URL` (default `http://localhost:8080`) and `E2E_SEED_PASSWORD` (default `change-me-seed`, the value from `infra/.env`). On failure Playwright keeps the trace and video in `test-results/`; `npx playwright show-report` opens the HTML report.
