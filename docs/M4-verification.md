# M4 — Release verification and handover

## Scope and evidence (December 6, 2026 local)

Baseline: supplied frontend/backend archives, project HLD/LLD, product backlog, team notes, Continue Learning and Course Spacing/Assessment Fix packages, and reported local results. This is an M4 handover, not a certification of the whole LMS. The last archive predates the latest assessment API normalization patch; user reports that patch works. No new runtime tests were executed in preparing these documents. Both supplied archives show flat test directories; do not infer local relocation from the earlier organization script.

| Evidence | Recorded status |
|---|---|
| Backend JaCoCo (Batch 4A, overall) | Instructions 98.22%, branches 96.88%, methods 97.66%, lines 98.59% |
| Backend JaCoCo (Batch 4A, M4) | Instructions 99.28%, branches 96.11%, methods 99.61%, lines 99.70% |
| Frontend Jest (Batch 4C, overall) | Statements 92.60%, branches 91.54%, functions 90.83%, lines 93.21% |
| M4 Playwright live journey | User reported pass before latest fixes; rerun required |
| Latest spacing and assessment contract fix | User reported working; fresh coverage and final integrated regression not supplied |

These are historical measurements, not fresh results. Overall frontend is below the required >95% on the last confirmed report. Do not claim all coverage gates passed. Preserve test counts and avoid excluding production files to raise coverage.

## Requirements traceability

| Backlog ID | Implementation and evidence | Status |
|---|---|---|
| P2-FE-008 | MyLearningPage, EnrollmentCard, CourseEnrollmentAction, learner/trainer assessment pages; component and workflow tests | Implemented; final regression pending |
| P2-BE-007 | EnrollmentService, EnrollmentController, V5; EnrollmentServiceTest, EnrollmentControllerTest, EnrollmentMigrationTest, M4CrossModuleIntegrationTest | Implemented under agreed DB isolation |
| P2-BE-008 | AssessmentService, QuestionManagementService, AssessmentSubmissionService, LearnerAttemptService, AssessmentResultService; service/controller/repository tests; live E2E | Implemented; final regression pending |
| P2-BE-009 | EnrollmentCompletionService and test; M3 required lesson progress | M3 caller and learner content route pending in snapshot |
| P2-BE-010 | Review EnrollmentServiceLookup and completed enrollment review entry | End-to-end completion/review verification pending |
| P2-BE-011 | M4 event publication, reporting counts; live E2E API assertions | API checks previously passed; M6 UI pending verification |
| P2-FE-011 | Jest, RTL, split mock tests, m4-journeys.spec.js | M4 E2E previously passed; final regression/overall coverage pending |
| P2-FE-012 | Feature README | Updated in this package; shared README owned by integration lead |
| P2-BE-013 | JUnit/Mockito service tests, historical JaCoCo | Historical coverage passes; rerun |
| P2-BE-014 | Repository/migration tests, M4CrossModuleIntegrationTest, live Playwright | Partial integrated evidence; study/review chain pending |
| P2-BE-016 | Backend M4 guide, endpoint table and Swagger verification steps | M4 documented; shared deployment docs/runtime Swagger check pending |
| P2-REL-001 | Demo below and release checklist | Pending final six-module verification |

The updated design and team agreements are the implementation baseline: one frontend/backend modular monolith, MySQL, no MongoDB in updated scope, individual databases rather than team_id. Confirm deviations from original blueprint with instructor/integration lead; no schema redesign is proposed.

## Repeatable demo

Use disposable dev DB and standard seeded administrator, assigned trainer, unassigned trainer, learner accounts (see existing data-dev.sql and e2e/helpers.js). Seed only after inspecting fixed IDs; never use production. Start backend with dev profile, then frontend in live mode. Create a fresh course and objective as trainer, publish, enroll as learner from catalogue, confirm My Learning. Trainer creates draft with one 10-point question, two options, one correct answer and 70% passing threshold. Show rejected duplicate correct option, publish valid draft. Learner submits wrong choice (0/10), retakes with correct choice (10/10), verifies score and history. Trainer sees named results and answer breakdown. Admin authorized results API is available; learner and unassigned trainer cannot access trainer results. Close assessment, cancel enrollment, verify history after refresh, re-enroll. Verify notification API and persisted enrollment count. Once M3 integrates, continue learning, complete required lessons, confirm COMPLETED status, leave a review and check completion count and review eligibility. Do not mark these last steps passed until actually exercised.

## Final release checklist

- [ ] Pull final development and review merge conflicts, especially DTO/adapter shape and shared CSS.
- [ ] Confirm M3 registers `/my-learning/:courseId/content` and derives learner identity from authenticated session; enforce enrollment ownership server-side.
- [ ] Confirm M3 calls completion synchronization after authorized progress writes; validate completion status, lesson progress and M5 review eligibility.
- [ ] Verify live M6 notification/reporting UI and completion counts; confirm admin results UI scope with M1.
- [ ] Backend: `mvn clean verify`; inspect fresh JaCoCo report and test results.
- [ ] Frontend: `npm ci`, `npm run test:run -- --coverage`, `npm run build`; retain final coverage summary and verify overall >95%.
- [ ] Start backend, live API mode, then `npm run test:e2e -- m4-journeys.spec.js`; rerun existing course journeys too.
- [ ] Browser: course card spacing at narrow/wide widths, existing draft points, add/edit/delete question/options, dynamic field minimum, publication, results/history, Continue learning and review navigation; inspect console.
- [ ] Open Swagger UI and `/v3/api-docs`; verify all M4 controller operations, schemas and authenticated example requests. Record missing or misleading descriptions for correction.
- [ ] Verify Git diff excludes local secrets, demo SQL, generated reports/traces, target, node_modules and unrelated module changes.
- [ ] Update evidence table with dated final results; integration lead links module guides from shared README; submit PR.

## Troubleshooting

ECONNREFUSED from Vite: confirm Spring Boot is running on expected port and DB/JWT variables are configured. Playwright not recognized: npm ci. Missing Chromium executable: npx playwright install chromium using installed package. Login remains on /login: verify seeded accounts and matching roles/passwords, inspect actual API response. NaN question points: inspect nested trainer detail response and adapter normalization; do not alter saved points to hide the bug. Continue learning Not Found: M3 route is not registered or URL contract differs. Report actual failures instead of weakening assertions.
