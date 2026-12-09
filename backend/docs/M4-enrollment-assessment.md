# M4 — Enrolment and Assessment backend

## Ownership and operation

One Spring Boot modular monolith; package `com.revature.p2.team.lms.enrollment`. Controllers enforce role checks and delegate to application services; services enforce ownership, eligibility and lifecycle; JPA repositories persist domain models. DTOs separate trainer and learner views. Shared M1 JWT, current-user and exception infrastructure is reused. JDK 25 (compiler target in project), Maven, MySQL for dev, test profile for isolated tests. From `backend/`:

```powershell
mvn clean verify
mvn spring-boot:run "-Dspring-boot.run.profiles=dev"
```

Set `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET` in the local environment; use a secret at least 32 characters long. Default port 8080 (`PORT` override). Flyway runs migrations and Hibernate validates the schema; use a compatible dev database. Inspect `data-dev.sql` before loading (fixed IDs); never run demo fixtures in production. Do not commit secrets. Swagger UI: http://localhost:8080/swagger-ui/index.html ; OpenAPI: http://localhost:8080/v3/api-docs . Springdoc dependency and security allowlist are present; confirm generated operations, JWT authorization and schemas in a running application. No runtime Swagger inspection was performed for this handover.

## Services and persistence

| Service | Responsibility |
|---|---|
| EnrollmentService | Create/reactivate, retrieve owned enrollment, cancel, access lookup, aggregate counts |
| EnrollmentCompletionService | Synchronize status from required-lesson completion |
| AssessmentAccessService | Learner/trainer access checks and course ownership |
| AssessmentService | Assessment lifecycle and publication validation |
| QuestionManagementService | Question/option operations and draft editing rules |
| LearnerAssessmentService | Eligible learner assessment access without answer keys |
| AssessmentSubmissionService / AssessmentSubmissionValidator | Validate complete answer set, score and persist attempt transactionally |
| LearnerAttemptService | Own attempt history and details |
| AssessmentResultService | Authorized trainer/admin result lists/details and learner names |

Migrations `V5__enrolment_tables.sql` and `V8__assessment_tables.sql` define M4 persistence; M5's `V9__reviews_enrollment_fk.sql` connects reviews. Enrollment unique learner/course key follows the team's individual-database agreement (no team_id). Cancellation soft-deactivates the row; reactivation preserves ID/date and prior attempts. Audit fields follow shared entity conventions. Assessment lifecycle: DRAFT → PUBLISHED → CLOSED; draft edits/deletion only. Active options and questions are ordered internally. Publication requires valid questions, at least two active options and exactly one correct answer per question. Reject a second correct option on save; publication validation remains a safeguard. Sequential question position is used in validation errors. Each correct answer earns full question points, incorrect earns zero; total possible score is sum of question points. Backend computes pass/fail against passing percentage, with integer points and bounded total. Answers/attempts persist together; retakes produce separate attempts. History remains accessible to its owner after cancellation. Trainer ownership and admin authorization govern result access. Concurrent correct-option writes remain a hardening opportunity; no database constraint for this rule is claimed.

## REST reference

All paths relative to `/api/v1`; authenticated JWT required for M4 operations. Role checks do not replace resource-level access checks.

| Method | Path | Role |
|---|---|---|
| POST | `/courses/{courseId}/enrollments` | Learner |
| GET | `/enrollments` | Learner |
| GET, DELETE | `/enrollments/{enrollmentId}` | Owner learner |
| GET | `/trainer/assessment-courses` | Trainer |
| GET, POST | `/courses/{courseId}/assessments` | Trainer |
| GET, PUT, DELETE | `/assessments/{assessmentId}` | Trainer |
| POST | `/assessments/{assessmentId}/publish`, `/assessments/{assessmentId}/close` | Trainer |
| GET, POST | `/assessments/{assessmentId}/questions` | Trainer |
| PUT, DELETE | `/questions/{questionId}` | Trainer |
| GET, POST | `/questions/{questionId}/options` | Trainer |
| PUT, DELETE | `/options/{optionId}` | Trainer |
| GET | `/courses/{courseId}/learner-assessments`, `/learner-assessments/{assessmentId}` | Eligible learner |
| POST | `/assessments/{assessmentId}/attempts` | Eligible learner |
| GET | `/assessments/{assessmentId}/attempts`, `/attempts`, `/attempts/{attemptId}` | Owner learner |
| GET | `/assessments/{assessmentId}/results`, `/assessments/{assessmentId}/results/learners/{learnerId}`, `/results/{attemptId}` | Authorized trainer/admin |
| GET | `/admin/assessments` | Admin |

Example draft body: `{"title":"Java quiz","description":"Practice","passingPercentage":70}`. Question body: `{"questionText":"Choose A","points":10,"displayOrder":1}`. Option body: `{"optionText":"A","correct":true,"displayOrder":1}`. Submission body: `{"answers":[{"questionId":14,"selectedOptionId":21}]}` (substitute actual IDs; include every required question). Confirm DTO constraints via Swagger/source. Trainer detail uses nested question records; learner DTOs omit correctness. Results include attempt identifiers internally, score, maximum score, pass outcome, submission timestamp and available metadata. Shared errors include validation 400, authentication 401, authorization 403, not found 404 and conflict 409 as applicable.

## Cross-module contracts

| Module | Contract and ownership |
|---|---|
| M1 | CurrentUser / IdentityService for identity, active roles and learner names; shared JWT and errors |
| M2 | CourseAccessService for publication and ownership; trainer course discovery |
| M3 | EnrollmentService.isLearnerEnrolled / requireActiveEnrollment; after authenticated enrollment-checked progress writes call EnrollmentCompletionService.synchronizeCompletion(learnerId, courseId). Service derives ACTIVE or COMPLETED using ContentService.isCourseComplete. M3 caller absent in inspected snapshot. |
| M5 | EnrollmentServiceLookup in review integration uses owned active enrollment and COMPLETED status for eligibility |
| M6 | EnrollmentConfirmed, AssessmentPublished, AssessmentCompleted events; NotificationReportingService handles events in originating transaction. EnrollmentService exposes enrolled learner IDs and active enrollment/completion counts. |

Do not import foreign repositories for convenience. Coordinate changes to shared routes, security, migrations and other modules with owners.

## Tests and release

`mvn test "-Dtest=M4CrossModuleIntegrationTest"` targets the cross-module suite; `mvn clean verify` runs full tests and produces JaCoCo under `target/site/jacoco/`. Service, controller, DTO, model, migration and repository tests cover validation, access, lifecycle and persistence. Inspect actual test profile before running to avoid using a shared/live database. See `../../docs/M4-verification.md` for traceability, evidence and demo. The supplied backend root README was empty; this module guide supplements it without overwriting shared documentation. Integration lead should link it and complete shared setup/deployment docs.
