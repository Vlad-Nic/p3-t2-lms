# Enterprise Monolithic LMS

## Project Scope
**Product:** Learning and Training Management System (LMS) for a corporate training organization. Primary roles are Administrator, Trainer and Learner. Capabilities include user identity, courses, learning content, enrollments, assessments, reviews, notifications and reporting.

**Architecture Constraint:** Modular monolith — one Spring Boot backend application and one deployable backend artifact, containing six modules.

**Technology Baseline:** Java 25, Spring Boot 4.1.2, React 19 + Vite, Spring Security (JWT), Spring Data JPA, Flyway, Maven, and MySQL.

## Modules
| Module | Owner | Scope | Primary Deliverable |
|---|---|---|---|
| **M1 — Identity, Users & Roles** | Kervin Benoit | Registration, login, profiles, role-based access, and account status | Spring Security, authentication, and authorization |
| **M2 — Course & Curriculum** | Elizabeth Amin Fassler | Catalogue, categories, trainer assignment, objectives, prerequisites, lifecycle, and search | Course and category APIs; publishing workflow |
| **M3 — Learning Content & Delivery** | Phillip Niskanovic | Ordered modules and lessons, resource metadata, learner progress, and completion | Content APIs and progress tracking |
| **M4 — Enrollment & Assessment** | Ashley Metzler | Enrollments, assessment creation, question bank, submissions, scoring, and attempts | Enrollment and assessment APIs |
| **M5 — Reviews & Learner Feedback** | Vladjimir Nicolas | Ratings, written reviews, moderation, and rating summaries | Review APIs and eligibility rules |
| **M6 — Notifications & Reporting** | Eoin Nash | In-app alerts, assessment and course notifications, completion summaries, and admin metrics | Notification and dashboard APIs |

## Getting Started

You need JDK 25, Node 22 and a local MySQL 8 database called `lms`.

1. **Backend** (port 8080): follow [`backend/README.md`](backend/README.md). Flyway creates the tables on the first start; then load `backend/src/main/resources/data-dev.sql` once for demo data.
2. **Frontend** (port 5173): follow [`frontend/README.md`](frontend/README.md) (`npm ci`, then `npm run dev`).
3. Open http://localhost:5173. Demo accounts (password `Password123!`): `admin1@lms.dev`, `trainer1@lms.dev`, `learner1@lms.dev`.
4. API documentation (Swagger), while the backend runs: **http://localhost:8080/swagger-ui.html**

| Check | Command | Folder |
|---|---|---|
| Backend tests + 96% coverage gate | `.\mvnw.cmd clean verify` | `backend` |
| Frontend tests | `npm test` | `frontend` |
| Browser (E2E) tests | `npm run test:e2e` (backend running) | `frontend` |

Every pull request to `Development` or `main` runs both in CI (`.github/workflows/ci.yml`).


## Module 2 Demo: Course & Curriculum

![Module 2 Demo: A learner finds a course, a trainer publishes one, an admin adds a category](https://github.com/Vlad-Nic/p2-t2-lms/blob/Development/assets/m2-demo.gif)

Full Demo: https://youtu.be/h8gFcpVGNqM

1. A **learner** searches the catalogue, filters by category and opens a course.
2. The learner opens a trainer page and gets the 403 page.
3. A **trainer** creates a course (it starts as DRAFT), adds a learning objective and publishes it.
4. The learner can now find the new course.
5. An **admin** sees every trainer's courses and adds a category.

## Project Structure

```text
p2-t2-lms/
├── .gitignore
├── README.md
├── .github/
│   └── workflows/
│       └── ci.yml
├── assets/
│   └── m2-demo.gif
├── backend/
│   ├── .gitattributes
│   ├── .gitignore
│   ├── mvnw
│   ├── mvnw.cmd
│   ├── pom.xml
│   ├── README.md
│   ├── .mvn/
│   │   └── wrapper/
│   │       └── maven-wrapper.properties
│   ├── docs/
│   │   ├── Diagram1-Use Case Diagram.webp
│   │   ├── Diagram3-Class Diagram.webp
│   │   ├── Diagram4-Sequence Diagram1.webp
│   │   ├── Diagram4-Sequence Diagram2.webp
│   │   ├── M4-enrollment-assessment.md
│   │   ├── m6-notifications-reporting.md
│   │   
│   └── src/
│       ├── main/
│       │   ├── java/
│       │   │   └── com/
│       │   │       └── revature/
│       │   │           └── p2/
│       │   │               └── team/
│       │   │                   └── lms/
│       │   │                       ├── LmsApplication.java
│       │   │                       ├── common/
│       │   │                       │   ├── config/
│       │   │                       │   │   ├── OpenApiConfig.java
│       │   │                       │   │   └── package-info.java
│       │   │                       │   ├── dto/
│       │   │                       │   │   └── package-info.java
│       │   │                       │   ├── exceptions/
│       │   │                       │   │   ├── ApiError.java
│       │   │                       │   │   ├── ApiException.java
│       │   │                       │   │   ├── ConflictException.java
│       │   │                       │   │   ├── GlobalExceptionHandler.java
│       │   │                       │   │   ├── NotFoundException.java
│       │   │                       │   │   ├── package-info.java
│       │   │                       │   │   └── security/
│       │   │                       │   │       └── package-info.java
│       │   │                       │   ├── logging/
│       │   │                       │   │   ├── package-info.java
│       │   │                       │   │   └── TraceIdFilter.java
│       │   │                       │   ├── model/
│       │   │                       │   │   └── AuditableEntity.java
│       │   │                       │   ├── security/
│       │   │                       │   │   ├── AuthenticatedUser.java
│       │   │                       │   │   ├── CurrentUser.java
│       │   │                       │   │   ├── JwtAuthenticationFilter.java
│       │   │                       │   │   ├── JwtProperties.java
│       │   │                       │   │   ├── JwtService.java
│       │   │                       │   │   ├── package-info.java
│       │   │                       │   │   ├── RoleName.java
│       │   │                       │   │   ├── SecurityConfig.java
│       │   │                       │   │   └── SecurityErrorHandlers.java
│       │   │                       │   └── validation/
│       │   │                       │       └── package-info.java
│       │   │                       ├── content/
│       │   │                       │   ├── controller/
│       │   │                       │   │   ├── ContentController.java
│       │   │                       │   │   └── package-info.java
│       │   │                       │   ├── domain/
│       │   │                       │   │   ├── CourseModule.java
│       │   │                       │   │   ├── LearnerProgress.java
│       │   │                       │   │   ├── LearningResource.java
│       │   │                       │   │   ├── Lesson.java
│       │   │                       │   │   ├── ProgressStatus.java
│       │   │                       │   │   └── ResourceType.java
│       │   │                       │   ├── dto/
│       │   │                       │   │   ├── CourseProgressResponse.java
│       │   │                       │   │   ├── CreateLessonRequest.java
│       │   │                       │   │   ├── CreateModuleRequest.java
│       │   │                       │   │   ├── CreateResourceRequest.java
│       │   │                       │   │   ├── LessonResponse.java
│       │   │                       │   │   ├── ModuleResponse.java
│       │   │                       │   │   ├── package-info.java
│       │   │                       │   │   ├── ProgressRequest.java
│       │   │                       │   │   ├── ProgressResponse.java
│       │   │                       │   │   ├── ReorderModulesRequest.java
│       │   │                       │   │   ├── ResourceResponse.java
│       │   │                       │   │   ├── UpdateLessonRequest.java
│       │   │                       │   │   └── UpdateModuleRequest.java
│       │   │                       │   ├── exception/
│       │   │                       │   │   ├── ContentExceptionHandler.java
│       │   │                       │   │   ├── InvalidOperationException.java
│       │   │                       │   │   └── ResourceNotFoundException.java
│       │   │                       │   ├── model/
│       │   │                       │   │   └── package-info.java
│       │   │                       │   ├── repository/
│       │   │                       │   │   ├── CourseModuleRepository.java
│       │   │                       │   │   ├── LearnerProgressRepository.java
│       │   │                       │   │   ├── LearningResourceRepository.java
│       │   │                       │   │   ├── LessonRepository.java
│       │   │                       │   │   └── package-info.java
│       │   │                       │   └── service/
│       │   │                       │       ├── ContentService.java
│       │   │                       │       ├── ContentServiceImpl.java
│       │   │                       │       └── package-info.java
│       │   │                       ├── course/
│       │   │                       │   ├── controller/
│       │   │                       │   │   ├── CategoryController.java
│       │   │                       │   │   ├── CourseController.java
│       │   │                       │   │   └── package-info.java
│       │   │                       │   ├── dto/
│       │   │                       │   │   ├── CategoryRequest.java
│       │   │                       │   │   ├── CategoryResponse.java
│       │   │                       │   │   ├── CourseObjectiveResponse.java
│       │   │                       │   │   ├── CoursePrerequisiteResponse.java
│       │   │                       │   │   ├── CourseReference.java
│       │   │                       │   │   ├── CourseResponse.java
│       │   │                       │   │   ├── CourseSummaryResponse.java
│       │   │                       │   │   ├── CreateCourseRequest.java
│       │   │                       │   │   ├── ObjectiveRequest.java
│       │   │                       │   │   ├── package-info.java
│       │   │                       │   │   ├── PageResponse.java
│       │   │                       │   │   ├── PrerequisiteRequest.java
│       │   │                       │   │   ├── TrainerRequest.java
│       │   │                       │   │   ├── TrainerSummaryResponse.java
│       │   │                       │   │   └── UpdateCourseRequest.java
│       │   │                       │   ├── enums/
│       │   │                       │   │   ├── CourseStatus.java
│       │   │                       │   │   └── package-info.java
│       │   │                       │   ├── model/
│       │   │                       │   │   ├── AuditedEntity.java
│       │   │                       │   │   ├── Category.java
│       │   │                       │   │   ├── Course.java
│       │   │                       │   │   ├── CourseObjective.java
│       │   │                       │   │   ├── CoursePrerequisite.java
│       │   │                       │   │   └── package-info.java
│       │   │                       │   ├── repository/
│       │   │                       │   │   ├── CategoryRepository.java
│       │   │                       │   │   ├── CourseObjectiveRepository.java
│       │   │                       │   │   ├── CoursePrerequisiteRepository.java
│       │   │                       │   │   ├── CourseRepository.java
│       │   │                       │   │   └── package-info.java
│       │   │                       │   └── service/
│       │   │                       │       ├── CategoryService.java
│       │   │                       │       ├── CourseAccessService.java
│       │   │                       │       ├── CourseManagementService.java
│       │   │                       │       ├── CourseQueryService.java
│       │   │                       │       ├── CourseService.java
│       │   │                       │       ├── CourseStatistics.java
│       │   │                       │       └── package-info.java
│       │   │                       ├── enrollment/
│       │   │                       │   ├── controller/
│       │   │                       │   │   ├── AssessmentController.java
│       │   │                       │   │   ├── AssessmentResultController.java
│       │   │                       │   │   ├── AssessmentSubmissionController.java
│       │   │                       │   │   ├── EnrollmentController.java
│       │   │                       │   │   ├── LearnerAssessmentController.java
│       │   │                       │   │   ├── LearnerAttemptController.java
│       │   │                       │   │   ├── package-info.java
│       │   │                       │   │   └── QuestionController.java
│       │   │                       │   ├── dto/
│       │   │                       │   │   ├── AnswerSubmissionRequest.java
│       │   │                       │   │   ├── AssessmentAttemptDetailResponse.java
│       │   │                       │   │   ├── AssessmentAttemptResponse.java
│       │   │                       │   │   ├── AssessmentRequest.java
│       │   │                       │   │   ├── AssessmentResponse.java
│       │   │                       │   │   ├── AssessmentSubmissionRequest.java
│       │   │                       │   │   ├── AttemptAnswerResponse.java
│       │   │                       │   │   ├── EnrollmentResponse.java
│       │   │                       │   │   ├── LearnerAssessmentDetailResponse.java
│       │   │                       │   │   ├── LearnerQuestionOptionResponse.java
│       │   │                       │   │   ├── LearnerQuestionResponse.java
│       │   │                       │   │   ├── package-info.java
│       │   │                       │   │   ├── QuestionOptionRequest.java
│       │   │                       │   │   ├── QuestionOptionResponse.java
│       │   │                       │   │   ├── QuestionRequest.java
│       │   │                       │   │   ├── QuestionResponse.java
│       │   │                       │   │   └── TrainerAssessmentDetailResponse.java
│       │   │                       │   ├── enums/
│       │   │                       │   │   ├── AssessmentStatus.java
│       │   │                       │   │   ├── EnrollmentStatus.java
│       │   │                       │   │   └── package-info.java
│       │   │                       │   ├── event/
│       │   │                       │   │   ├── AssessmentCompleted.java
│       │   │                       │   │   ├── AssessmentPublished.java
│       │   │                       │   │   └── EnrollmentConfirmed.java
│       │   │                       │   ├── exception/
│       │   │                       │   │   ├── AssessmentAttemptNotFoundException.java
│       │   │                       │   │   ├── AssessmentNotFoundException.java
│       │   │                       │   │   ├── DuplicateEnrollmentException.java
│       │   │                       │   │   ├── InvalidAssessmentConfigurationException.java
│       │   │                       │   │   ├── InvalidAssessmentInputException.java
│       │   │                       │   │   ├── InvalidAssessmentStateException.java
│       │   │                       │   │   ├── QuestionNotFoundException.java
│       │   │                       │   │   └── QuestionOptionNotFoundException.java
│       │   │                       │   ├── model/
│       │   │                       │   │   ├── Assessment.java
│       │   │                       │   │   ├── AssessmentAttempt.java
│       │   │                       │   │   ├── AttemptAnswer.java
│       │   │                       │   │   ├── Enrollment.java
│       │   │                       │   │   ├── package-info.java
│       │   │                       │   │   ├── Question.java
│       │   │                       │   │   └── QuestionOption.java
│       │   │                       │   ├── repository/
│       │   │                       │   │   ├── AssessmentAttemptRepository.java
│       │   │                       │   │   ├── AssessmentRepository.java
│       │   │                       │   │   ├── AttemptAnswerRepository.java
│       │   │                       │   │   ├── EnrollmentRepository.java
│       │   │                       │   │   ├── package-info.java
│       │   │                       │   │   ├── QuestionOptionRepository.java
│       │   │                       │   │   └── QuestionRepository.java
│       │   │                       │   └── service/
│       │   │                       │       ├── AssessmentAccessService.java
│       │   │                       │       ├── AssessmentResultService.java
│       │   │                       │       ├── AssessmentService.java
│       │   │                       │       ├── AssessmentSubmissionService.java
│       │   │                       │       ├── AssessmentSubmissionValidator.java
│       │   │                       │       ├── EnrollmentCompletionService.java
│       │   │                       │       ├── EnrollmentService.java
│       │   │                       │       ├── LearnerAssessmentService.java
│       │   │                       │       ├── LearnerAttemptService.java
│       │   │                       │       ├── package-info.java
│       │   │                       │       └── QuestionManagementService.java
│       │   │                       ├── identity/
│       │   │                       │   ├── controller/
│       │   │                       │   │   ├── AdminUserController.java
│       │   │                       │   │   ├── AuthController.java
│       │   │                       │   │   ├── package-info.java
│       │   │                       │   │   └── UserController.java
│       │   │                       │   ├── dto/
│       │   │                       │   │   ├── AdminUserPage.java
│       │   │                       │   │   ├── AdminUserResponse.java
│       │   │                       │   │   ├── AuthResponse.java
│       │   │                       │   │   ├── LoginRequest.java
│       │   │                       │   │   ├── package-info.java
│       │   │                       │   │   ├── RegisterRequest.java
│       │   │                       │   │   ├── UpdateUserRolesRequest.java
│       │   │                       │   │   ├── UpdateUserStatusRequest.java
│       │   │                       │   │   ├── UserResponse.java
│       │   │                       │   │   └── UserSummary.java
│       │   │                       │   ├── model/
│       │   │                       │   │   ├── package-info.java
│       │   │                       │   │   ├── Role.java
│       │   │                       │   │   ├── User.java
│       │   │                       │   │   └── UserRole.java
│       │   │                       │   ├── repository/
│       │   │                       │   │   ├── package-info.java
│       │   │                       │   │   ├── RoleRepository.java
│       │   │                       │   │   ├── UserRepository.java
│       │   │                       │   │   └── UserRoleRepository.java
│       │   │                       │   └── service/
│       │   │                       │       ├── AuthService.java
│       │   │                       │       ├── IdentityService.java
│       │   │                       │       ├── IdentityServiceImpl.java
│       │   │                       │       ├── package-info.java
│       │   │                       │       └── UserAdminService.java
│       │   │                       ├── notification/
│       │   │                       │   ├── controller/
│       │   │                       │   │   ├── AdminReportController.java
│       │   │                       │   │   ├── NotificationController.java
│       │   │                       │   │   └── package-info.java
│       │   │                       │   ├── dto/
│       │   │                       │   │   ├── AdminReportSummary.java
│       │   │                       │   │   ├── NotificationResponse.java
│       │   │                       │   │   └── package-info.java
│       │   │                       │   ├── model/
│       │   │                       │   │   ├── Notification.java
│       │   │                       │   │   └── package-info.java
│       │   │                       │   ├── repository/
│       │   │                       │   │   ├── NotificationRepository.java
│       │   │                       │   │   └── package-info.java
│       │   │                       │   └── service/
│       │   │                       │       ├── NotificationReportingService.java
│       │   │                       │       └── package-info.java
│       │   │                       └── review/
│       │   │                           ├── controller/
│       │   │                           │   ├── package-info.java
│       │   │                           │   └── ReviewController.java
│       │   │                           ├── dto/
│       │   │                           │   ├── CreateReviewRequest.java
│       │   │                           │   ├── ModerateReviewRequest.java
│       │   │                           │   ├── ModerationQueueItemResponse.java
│       │   │                           │   ├── package-info.java
│       │   │                           │   ├── RatingSummaryResponse.java
│       │   │                           │   └── ReviewResponse.java
│       │   │                           ├── enums/
│       │   │                           │   ├── package-info.java
│       │   │                           │   └── ReviewModerationStatus.java
│       │   │                           ├── integration/
│       │   │                           │   ├── CourseQueryVisibility.java
│       │   │                           │   ├── CourseVisibility.java
│       │   │                           │   ├── EnrollmentLookup.java
│       │   │                           │   ├── EnrollmentServiceLookup.java
│       │   │                           │   └── EnrollmentSnapshot.java
│       │   │                           ├── model/
│       │   │                           │   ├── package-info.java
│       │   │                           │   └── Review.java
│       │   │                           ├── repository/
│       │   │                           │   ├── package-info.java
│       │   │                           │   └── ReviewRepository.java
│       │   │                           └── service/
│       │   │                               ├── package-info.java
│       │   │                               └── ReviewService.java
│       │   └── resources/
│       │       ├── application-dev.yml
│       │       ├── application-prod.yml
│       │       ├── application-stage.yml
│       │       ├── application-test.yml
│       │       ├── application.yml
│       │       ├── data-dev.sql
│       │       ├── data-prod.sql
│       │       ├── data-stage.sql
│       │       ├── data-test.sql
│       │       ├── schema.sql
│       │       └── db/
│       │           └── migration/
│       │               ├── V1__baseline.sql
│       │               ├── V2__identity_tables.sql
│       │               ├── V3__course_tables.sql
│       │               ├── V4__content_tables.sql
│       │               ├── V5__enrolment_tables.sql
│       │               ├── V6__review_tables.sql
│       │               ├── V7__notification_tables.sql
│       │               ├── V7_1__create_notifications.sql
│       │               ├── V8__assessment_tables.sql
│       │               ├── V9__reviews_enrollment_fk.sql
│       │               └── V10__course_catalog_tables.sql
│       └── test/
│           ├── java/
│           │   └── com/
│           │       └── revature/
│           │           └── p2/
│           │               └── team/
│           │                   └── lms/
│           │                       ├── LmsApplicationTests.java
│           │                       ├── common/
│           │                       │   ├── exceptions/
│           │                       │   │   └── GlobalExceptionHandlerTest.java
│           │                       │   ├── logging/
│           │                       │   │   └── TraceIdFilterTest.java
│           │                       │   └── security/
│           │                       │       ├── CorsConfigTest.java
│           │                       │       ├── CurrentUserTest.java
│           │                       │       ├── JwtAuthenticationFilterTest.java
│           │                       │       ├── JwtServiceTest.java
│           │                       │       └── SecurityErrorHandlersTest.java
│           │                       ├── content/
│           │                       │   ├── .gitkeep
│           │                       │   ├── controller/
│           │                       │   │   └── ContentControllerTest.java
│           │                       │   ├── domain/
│           │                       │   │   ├── ContentDomainTest.java
│           │                       │   │   ├── ContentIntegrationTest.java
│           │                       │   │   ├── CourseModuleTest.java
│           │                       │   │   ├── LearnerProgressTest.java
│           │                       │   │   ├── LearningResourceTest.java
│           │                       │   │   └── LessonTest.java
│           │                       │   ├── dto/
│           │                       │   │   ├── ContentDtoTest.java
│           │                       │   │   ├── CreateLessonRequestTest.java
│           │                       │   │   ├── CreateModuleRequestTest.java
│           │                       │   │   ├── CreateResourceRequestTest.java
│           │                       │   │   ├── UpdateLessonRequestTest.java
│           │                       │   │   └── UpdateModuleRequestTest.java
│           │                       │   ├── repository/
│           │                       │   │   ├── CourseModuleRepositoryTest.java
│           │                       │   │   ├── LearnerProgressRepositoryTest.java
│           │                       │   │   ├── LearningResourceRepositoryTest.java
│           │                       │   │   └── LessonRepositoryTest.java
│           │                       │   └── service/
│           │                       │       └── ContentServiceImplTest.java
│           │                       ├── course/
│           │                       │   ├── .gitkeep
│           │                       │   ├── CourseMigrationTest.java
│           │                       │   ├── DevSeedDataTest.java
│           │                       │   ├── controller/
│           │                       │   │   ├── CourseControllerTest.java
│           │                       │   │   ├── CourseManagementControllerTest.java
│           │                       │   │   └── CourseOpenApiDocsTest.java
│           │                       │   ├── dto/
│           │                       │   │   ├── CourseResponseTest.java
│           │                       │   │   └── PageResponseTest.java
│           │                       │   ├── model/
│           │                       │   │   └── CourseModelTest.java
│           │                       │   ├── repository/
│           │                       │   │   ├── CategoryRepositoryTest.java
│           │                       │   │   └── CourseRepositoryTest.java
│           │                       │   └── service/
│           │                       │       ├── CategoryServiceTest.java
│           │                       │       ├── CourseAccessServiceTest.java
│           │                       │       ├── CourseManagementServiceTest.java
│           │                       │       ├── CourseQueryServiceTest.java
│           │                       │       ├── CourseServiceEditingTest.java
│           │                       │       └── CourseServiceTest.java
│           │                       ├── enrollment/
│           │                       │   ├── .gitkeep
│           │                       │   ├── AssessmentAccessServiceTest.java
│           │                       │   ├── AssessmentAttemptTest.java
│           │                       │   ├── AssessmentControllerTest.java
│           │                       │   ├── AssessmentDtoTest.java
│           │                       │   ├── AssessmentExceptionTest.java
│           │                       │   ├── AssessmentMigrationTest.java
│           │                       │   ├── AssessmentRepositoryIntegrationTest.java
│           │                       │   ├── AssessmentResultControllerTest.java
│           │                       │   ├── AssessmentResultServiceTest.java
│           │                       │   ├── AssessmentServiceTest.java
│           │                       │   ├── AssessmentSubmissionControllerTest.java
│           │                       │   ├── AssessmentSubmissionDtoTest.java
│           │                       │   ├── AssessmentSubmissionServiceTest.java
│           │                       │   ├── AssessmentSubmissionValidatorTest.java
│           │                       │   ├── AssessmentTest.java
│           │                       │   ├── AttemptAnswerTest.java
│           │                       │   ├── EnrollmentCompletionServiceTest.java
│           │                       │   ├── EnrollmentControllerTest.java
│           │                       │   ├── EnrollmentMigrationTest.java
│           │                       │   ├── EnrollmentResponseTest.java
│           │                       │   ├── EnrollmentServiceTest.java
│           │                       │   ├── EnrollmentTest.java
│           │                       │   ├── LearnerAssessmentControllerTest.java
│           │                       │   ├── LearnerAssessmentServiceTest.java
│           │                       │   ├── LearnerAttemptControllerTest.java
│           │                       │   ├── LearnerAttemptServiceTest.java
│           │                       │   ├── M4CrossModuleIntegrationTest.java
│           │                       │   ├── QuestionControllerTest.java
│           │                       │   ├── QuestionManagementServiceTest.java
│           │                       │   ├── QuestionOptionTest.java
│           │                       │   └── QuestionTest.java
│           │                       ├── identity/
│           │                       │   ├── .gitkeep
│           │                       │   ├── controller/
│           │                       │   │   ├── AdminUserControllerTest.java
│           │                       │   │   └── AuthControllerTest.java
│           │                       │   └── service/
│           │                       │       └── IdentityServiceImplTest.java
│           │                       ├── notification/
│           │                       │   ├── .gitkeep
│           │                       │   ├── controller/
│           │                       │   │   ├── AdminReportControllerTest.java
│           │                       │   │   └── NotificationControllerTest.java
│           │                       │   ├── repository/
│           │                       │   │   └── NotificationRepositoryTest.java
│           │                       │   └── service/
│           │                       │       ├── AssessmentNotificationTransactionTest.java
│           │                       │       ├── EnrollmentNotificationTest.java
│           │                       │       └── NotificationReportingServiceTest.java
│           │                       └── review/
│           │                           ├── .gitkeep
│           │                           ├── controller/
│           │                           │   └── ReviewControllerTest.java
│           │                           ├── integration/
│           │                           │   ├── CourseQueryVisibilityTest.java
│           │                           │   └── EnrollmentServiceLookupTest.java
│           │                           ├── repository/
│           │                           │   └── ReviewRepositoryTest.java
│           │                           └── service/
│           │                               └── ReviewServiceTest.java
│           └── resources/
│               └── application-test.yml
├── docs/
│   └── M4-verification.md
├── frontend/
│   ├── .gitignore
│   ├── babel.config.cjs
│   ├── index.html
│   ├── jest.config.cjs
│   ├── package-lock.json
│   ├── package.json
│   ├── playwright.config.js
│   ├── README.md
│   ├── vite.config.js
│   ├── e2e/
│   │   ├── course-journeys.spec.js
│   │   ├── helpers.js
│   │   └── m4-journeys.spec.js
│   ├── public/
│   │   └── .gitkeep
│   └── src/
│       ├── App.jsx
│       ├── App.m6.test.jsx
│       ├── App.test.jsx
│       ├── main.jsx
│       ├── main.test.jsx
│       ├── components/
│       │   ├── .gitkeep
│       │   ├── atoms/
│       │   │   ├── Button.jsx
│       │   │   └── TextInput.jsx
│       │   ├── organisms/
│       │   │   └── NavBar.jsx
│       │   └── templates/
│       │       └── AppLayout.jsx
│       ├── config/
│       │   ├── apiConfig.js
│       │   └── navigation.js
│       ├── features/
│       │   ├── courses/
│       │   │   ├── README.md
│       │   │   ├── components/
│       │   │   │   ├── molecules/
│       │   │   │   │   ├── CourseFilters.jsx
│       │   │   │   │   ├── CourseObjectiveField.jsx
│       │   │   │   │   ├── CoursePrerequisiteSelect.jsx
│       │   │   │   │   └── CourseSearchBar.jsx
│       │   │   │   ├── organisms/
│       │   │   │   │   ├── CategoryForm.jsx
│       │   │   │   │   ├── CourseCard.jsx
│       │   │   │   │   ├── CourseForm.jsx
│       │   │   │   │   └── CourseList.jsx
│       │   │   │   └── templates/
│       │   │   │       └── CourseManagementLayout.jsx
│       │   │   ├── mocks/
│       │   │   │   └── courseFixtures.js
│       │   │   ├── pages/
│       │   │   │   ├── CourseCatalogPage.jsx
│       │   │   │   ├── CourseCatalogRoute.jsx
│       │   │   │   ├── CourseDetailsPage.jsx
│       │   │   │   ├── CourseDetailsRoute.jsx
│       │   │   │   ├── CourseEditorPage.jsx
│       │   │   │   ├── CourseManagementRoutes.jsx
│       │   │   │   ├── ManageCategoriesPage.jsx
│       │   │   │   └── ManageCoursesPage.jsx
│       │   │   ├── services/
│       │   │   │   ├── courseApi.js
│       │   │   │   └── courseErrorMessages.js
│       │   │   ├── styles/
│       │   │   │   └── courses.css
│       │   │   ├── tests/
│       │   │   │   ├── courseApi.test.js
│       │   │   │   ├── courseApiManagement.test.js
│       │   │   │   ├── CourseCard.test.jsx
│       │   │   │   ├── CourseCatalogControls.test.jsx
│       │   │   │   ├── CourseCatalogPage.test.jsx
│       │   │   │   ├── CourseCatalogPagination.test.jsx
│       │   │   │   ├── CourseCategoryChips.test.jsx
│       │   │   │   ├── CourseDetailsPage.test.jsx
│       │   │   │   ├── CourseEditorPage.test.jsx
│       │   │   │   ├── CourseEnrollment.test.jsx
│       │   │   │   ├── CourseFilters.test.jsx
│       │   │   │   ├── CourseForm.test.jsx
│       │   │   │   ├── CourseList.test.jsx
│       │   │   │   ├── CourseManagementRoutes.test.jsx
│       │   │   │   ├── CourseRoutes.test.jsx
│       │   │   │   ├── CourseSearchBar.test.jsx
│       │   │   │   ├── ManageCategoriesPage.test.jsx
│       │   │   │   └── ManageCoursesPage.test.jsx
│       │   │   └── types/
│       │   │       └── course.types.js
│       │   ├── enrollments/
│       │   │   ├── README.md
│       │   │   ├── components/
│       │   │   │   ├── atoms/
│       │   │   │   │   ├── Card.jsx
│       │   │   │   │   ├── ProgressBar.jsx
│       │   │   │   │   └── StatusBadge.jsx
│       │   │   │   ├── molecules/
│       │   │   │   │   ├── AssessmentCard.jsx
│       │   │   │   │   ├── CourseSelector.jsx
│       │   │   │   │   ├── EmptyState.jsx
│       │   │   │   │   ├── FeedbackMessage.jsx
│       │   │   │   │   ├── LoadingState.jsx
│       │   │   │   │   ├── PageHeader.jsx
│       │   │   │   │   └── SummaryMetric.jsx
│       │   │   │   └── organisms/
│       │   │   │       ├── AssessmentAttempt.jsx
│       │   │   │       ├── AssessmentDetails.jsx
│       │   │   │       ├── AssessmentForm.jsx
│       │   │   │       ├── AssessmentResult.jsx
│       │   │   │       ├── CourseEnrollmentAction.jsx
│       │   │   │       ├── EnrollmentCard.jsx
│       │   │   │       ├── QuestionEditor.jsx
│       │   │   │       ├── QuestionManagement.jsx
│       │   │   │       └── TrainerResults.jsx
│       │   │   ├── mocks/
│       │   │   │   ├── assessmentMock.js
│       │   │   │   └── enrollmentMock.js
│       │   │   ├── pages/
│       │   │   │   ├── LearnerAssessmentsPage.jsx
│       │   │   │   ├── LearnerAttemptHistoryPage.jsx
│       │   │   │   ├── MyLearningPage.jsx
│       │   │   │   └── TrainerAssessmentsPage.jsx
│       │   │   ├── services/
│       │   │   │   ├── assessmentApi.js
│       │   │   │   ├── assessmentService.js
│       │   │   │   ├── courseDiscoveryApi.js
│       │   │   │   ├── enrollmentApi.js
│       │   │   │   ├── enrollmentCourseService.js
│       │   │   │   └── enrollmentService.js
│       │   │   ├── styles/
│       │   │   │   ├── assessments.css
│       │   │   │   ├── m4-base.css
│       │   │   │   ├── m4-theme.css
│       │   │   │   ├── my-learning.css
│       │   │   │   └── trainer-assessments.css
│       │   │   └── tests/
│       │   │       ├── assessmentApi.test.js
│       │   │       ├── AssessmentCard.test.jsx
│       │   │       ├── AssessmentForm.test.jsx
│       │   │       ├── assessmentMock.crud.test.js
│       │   │       ├── assessmentMock.eligibility.test.js
│       │   │       ├── assessmentMock.history.test.js
│       │   │       ├── assessmentMock.lifecycle.test.js
│       │   │       ├── assessmentMock.options.test.js
│       │   │       ├── assessmentMock.questions.test.js
│       │   │       ├── assessmentMock.results.test.js
│       │   │       ├── assessmentMock.submission.test.js
│       │   │       ├── Card.test.jsx
│       │   │       ├── CourseDiscoveryApi.test.js
│       │   │       ├── CourseEnrollmentAction.test.jsx
│       │   │       ├── CourseSelector.test.jsx
│       │   │       ├── EmptyState.test.jsx
│       │   │       ├── enrollmentApi.test.js
│       │   │       ├── EnrollmentCard.test.jsx
│       │   │       ├── enrollmentCourseService.test.js
│       │   │       ├── enrollmentMock.test.js
│       │   │       ├── FeedbackMessage.test.jsx
│       │   │       ├── LearnerAssessmentsLive.test.jsx
│       │   │       ├── LearnerAttemptHistoryPage.test.jsx
│       │   │       ├── LearnerWorkflow.test.jsx
│       │   │       ├── LoadingState.test.jsx
│       │   │       ├── MyLearningPage.test.jsx
│       │   │       ├── PageHeader.test.jsx
│       │   │       ├── ProgressBar.test.jsx
│       │   │       ├── QuestionEditor.test.jsx
│       │   │       ├── serviceSelectors.test.js
│       │   │       ├── StatusBadge.test.jsx
│       │   │       ├── SummaryMetric.test.jsx
│       │   │       ├── TrainerAssessmentManagement.test.jsx
│       │   │       ├── TrainerAssessmentsPage.test.jsx
│       │   │       └── TrainerResults.test.jsx
│       │   ├── identity/
│       │   │   ├── auth/
│       │   │   │   ├── AuthContext.jsx
│       │   │   │   ├── ProtectedRoute.jsx
│       │   │   │   └── roles.js
│       │   │   ├── components/
│       │   │   │   ├── molecules/
│       │   │   │   │   └── FormField.jsx
│       │   │   │   ├── organisms/
│       │   │   │   │   ├── LoginForm.jsx
│       │   │   │   │   └── RegisterForm.jsx
│       │   │   │   └── templates/
│       │   │   │       └── AuthLayout.jsx
│       │   │   ├── mocks/
│       │   │   │   └── authMock.js
│       │   │   ├── pages/
│       │   │   │   ├── LoginPage.jsx
│       │   │   │   ├── LoginRoute.jsx
│       │   │   │   ├── ManageUsersPage.jsx
│       │   │   │   ├── RegisterPage.jsx
│       │   │   │   └── RegisterRoute.jsx
│       │   │   ├── services/
│       │   │   │   ├── adminUserApi.js
│       │   │   │   ├── authApi.js
│       │   │   │   ├── authErrors.js
│       │   │   │   └── session.js
│       │   │   └── tests/
│       │   │       ├── adminUserApi.test.js
│       │   │       ├── authApi.test.js
│       │   │       ├── AuthContext.test.jsx
│       │   │       ├── LoginForm.test.jsx
│       │   │       ├── LoginPage.test.jsx
│       │   │       ├── LoginRoute.test.jsx
│       │   │       ├── ManageUsersPage.test.jsx
│       │   │       ├── NavBar.test.jsx
│       │   │       ├── RegisterForm.test.jsx
│       │   │       ├── RegisterPage.test.jsx
│       │   │       ├── roles.test.js
│       │   │       └── session.test.js
│       │   ├── notifications/
│       │   │   ├── NotificationCenter.jsx
│       │   │   ├── NotificationCenter.test.jsx
│       │   │   ├── NotificationPanel.css
│       │   │   ├── NotificationPanel.jsx
│       │   │   ├── NotificationPanel.test.jsx
│       │   │   ├── NotificationStates.test.jsx
│       │   │   ├── README.md
│       │   │   ├── components/
│       │   │   │   ├── atoms/
│       │   │   │   │   └── NotificationBell.jsx
│       │   │   │   └── molecules/
│       │   │   │       └── NotificationItem.jsx
│       │   │   └── mocks/
│       │   │       └── previewNotifications.js
│       │   ├── reporting/
│       │   │   ├── README.md
│       │   │   ├── components/
│       │   │   │   ├── molecules/
│       │   │   │   │   └── MetricCard.jsx
│       │   │   │   └── organisms/
│       │   │   │       ├── LearnerCompletionSummary.jsx
│       │   │   │       ├── LearnerCompletionSummary.test.jsx
│       │   │   │       └── LearnerCompletionSummaryStates.test.jsx
│       │   │   ├── mocks/
│       │   │   │   ├── previewCompletionSummary.js
│       │   │   │   └── previewSummary.js
│       │   │   └── pages/
│       │   │       ├── AdminDashboardFeedback.test.jsx
│       │   │       ├── AdminDashboardPage.css
│       │   │       ├── AdminDashboardPage.jsx
│       │   │       ├── AdminDashboardPage.test.jsx
│       │   │       └── AdminDashboardStates.test.jsx
│       │   └── reviews/
│       │       ├── README.md
│       │       ├── reviews.css
│       │       ├── components/
│       │       │   ├── atoms/
│       │       │   │   └── RatingStars.jsx
│       │       │   ├── molecules/
│       │       │   │   ├── ModerationQueueItem.jsx
│       │       │   │   └── RatingInput.jsx
│       │       │   └── organisms/
│       │       │       ├── CourseRatingSummary.jsx
│       │       │       ├── CourseReviewsTeaser.jsx
│       │       │       ├── LearnerReviewPanel.jsx
│       │       │       ├── ReviewForm.jsx
│       │       │       └── ReviewList.jsx
│       │       ├── pages/
│       │       │   ├── CourseReviewsPage.jsx
│       │       │   ├── CourseReviewsRoute.jsx
│       │       │   └── ReviewModerationPage.jsx
│       │       ├── services/
│       │       │   └── reviewApi.js
│       │       └── tests/
│       │           ├── CourseRatingSummary.test.jsx
│       │           ├── CourseReviewsPage.test.jsx
│       │           ├── CourseReviewsRoute.test.jsx
│       │           ├── CourseReviewsTeaser.test.jsx
│       │           ├── LearnerReviewPanel.test.jsx
│       │           ├── LeaveReviewLink.test.jsx
│       │           ├── ModerationQueueItem.test.jsx
│       │           ├── MyLearningToReviews.test.jsx
│       │           ├── RatingInput.test.jsx
│       │           ├── RatingStars.test.jsx
│       │           ├── reviewApi.test.js
│       │           ├── ReviewForm.test.jsx
│       │           ├── ReviewList.test.jsx
│       │           ├── ReviewModerationPage.test.jsx
│       │           └── ReviewModerationRoute.test.jsx
│       ├── hooks/
│       │   └── .gitkeep
│       ├── pages/
│       │   ├── .gitkeep
│       │   ├── CourseContentPage.jsx
│       │   ├── DashboardPage.jsx
│       │   ├── DashboardPage.reporting.test.jsx
│       │   ├── ForbiddenPage.jsx
│       │   ├── NotFoundPage.jsx
│       │   ├── PlaceholderPage.jsx
│       │   └── TrainerContentManagerPage.jsx
│       ├── routes/
│       │   └── AppRoutes.jsx
│       ├── services/
│       │   ├── .gitkeep
│       │   ├── apiClient.js
│       │   ├── apiClient.test.js
│       │   ├── apiError.js
│       │   └── contentService.js
│       ├── styles/
│       │   └── theme.css
│       └── test/
│           ├── CourseContentPage.test.jsx
│           ├── setupTests.js
│           ├── styleMock.cjs
│           └── TrainerContentManagerPage.test.jsx
└── postman/
    └── M2-courses.postman_collection.json
```
