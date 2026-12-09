# LMS Backend (Spring Boot)

One Spring Boot application for all six modules of the Team 2 LMS. It serves the REST API
under `/api/v1` on port 8080 and stores data in MySQL. Flyway builds the tables.

## Prerequisites

| Tool | Version | Check with |
| --- | --- | --- |
| Java (JDK) | 25 | `java -version` |
| MySQL | 8.x, with an empty database called `lms` | `mysql --version` |
| Maven | not needed; use the wrapper `mvnw` / `mvnw.cmd` | |

Spring Boot 4.1.2. CI (`.github/workflows/ci.yml`) builds with JDK 25.

## Run it (Windows PowerShell)

```powershell
cd backend
$env:DB_URL = "jdbc:mysql://localhost:3306/lms"
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "<your MySQL password>"
$env:JWT_SECRET = "<any text of 32 or more characters>"
$env:SPRING_PROFILES_ACTIVE = "dev"
.\mvnw.cmd spring-boot:run
```

It is ready when it prints `Started LmsApplication`. On macOS/Linux use `export` and `./mvnw`.

If PowerShell says `JAVA_HOME` is not set:
`$env:JAVA_HOME = "C:\Program Files\Java\jdk-25.0.4.1"` (use your installed folder).

### Environment variables

| Name | Required | Meaning |
| --- | --- | --- |
| `DB_URL` | yes | MySQL JDBC URL |
| `DB_USERNAME`, `DB_PASSWORD` | yes | MySQL login |
| `JWT_SECRET` | yes | Key that signs login tokens. Never commit it. |
| `PORT` | no | Defaults to 8080 |
| `SPRING_PROFILES_ACTIVE` | no | `dev`, `stage` or `prod` |

### Demo data

Flyway creates the tables but does not load demo rows (`spring.sql.init.mode: never`).
Load `src/main/resources/data-dev.sql` into `lms` once, after the first start:

```powershell
Get-Content .\src\main\resources\data-dev.sql | mysql -u root -p lms
```

It uses `INSERT IGNORE`, so running it again is safe.

### Demo logins

Every account uses the password **`Password123!`**.

| Email | Role | Name | Opens on |
| --- | --- | --- | --- |
| `admin1@lms.dev` | ADMIN + TRAINER | Alice Admin | `/admin` |
| `admin2@lms.dev` | ADMIN | Aaron Adams | `/admin` |
| `trainer1@lms.dev` | TRAINER | Tina Turner | `/trainer` |
| `trainer2@lms.dev` | TRAINER | Tom Thompson | `/trainer` |
| `trainer3@lms.dev` | TRAINER | Teresa Torres | `/trainer` |
| `trainer4@lms.dev` | TRAINER | Tyler Tate | `/trainer` |
| `learner1@lms.dev` … `learner8@lms.dev` | LEARNER | Liam, Lara, Leo, Lucy, Logan, Lily, Lucas, Layla | `/dashboard` |
| `inactive@lms.dev` | LEARNER (inactive) | Ivan Inactive | login is refused |

These are fake local test users from `backend/src/main/resources/data-dev.sql`. They exist only after you load that file into your own MySQL `lms` database. Never put real passwords (your MySQL password, `JWT_SECRET`) in a README.

In Swagger, call `POST /api/v1/auth/login` with one of these, then click **Authorize** and paste the `accessToken`.

`data-stage.sql` and `data-prod.sql` are placeholders.

## Profiles

| Profile | File | Database |
| --- | --- | --- |
| (default) | `application.yml` | MySQL; Hibernate only validates the schema, Flyway changes it |
| `dev` | `application-dev.yml` | MySQL; also prints SQL |
| `stage`, `prod` | `application-stage.yml`, `application-prod.yml` | MySQL from the environment |
| `test` | `src/test/resources/application-test.yml` | In-memory H2 in MySQL mode (tests only) |

## Database migrations (Flyway)

Files in `src/main/resources/db/migration`. Never edit a migration that is already
merged; add a new version instead.

| Version | Tables | Module |
| --- | --- | --- |
| V1 | baseline (empty placeholder) | shared |
| V2 | identity (users, roles) | M1 |
| V3 | empty placeholder (courses are in V10) | M2 |
| V4 | content (modules, lessons, resources, progress) | M3 |
| V5 | enrolments | M4 |
| V6 | reviews | M5 |
| V7, V7_1 | notifications | M6 |
| V8 | assessments | M4 |
| V9 | review → enrolment foreign key | M5 |
| V10 | course catalogue (categories, courses, objectives, prerequisites) | M2 |

## Code layout

```text
src/main/java/com/revature/p2/team/lms/
├── LmsApplication.java
├── common/        # shared: config, dto, exceptions, logging, model, security (JWT), validation
├── identity/      # M1: auth, users, roles
├── course/        # M2: courses, categories, objectives, prerequisites
├── content/       # M3: course modules, lessons, resources, learner progress
├── enrollment/    # M4: enrolments, assessments, questions, attempts, results
├── review/        # M5: reviews, ratings, moderation
└── notification/  # M6: notifications, admin report summary
```

Each module uses `controller/`, `dto/`, `model/`, `repository/` and `service/` packages.
Modules call each other through services, not through another module's repositories.

## API

| Base path | Module |
| --- | --- |
| `/api/v1/auth`, `/api/v1/users`, `/api/v1/admin/users` | M1 |
| `/api/v1/courses`, `/api/v1/categories` | M2 |
| `/api/v1/courses/{id}/content`, `/modules`, `/lessons`, `/learners/{id}/...` | M3 |
| `/api/v1/enrollments`, `/assessments`, `/questions`, `/attempts`, `/results` | M4 |
| `/api/v1/courses/{id}/reviews`, `/reviews`, `/enrollments/{id}/review(s)` | M5 |
| `/api/v1/notifications`, `/api/v1/admin/reports` | M6 |

Only `POST /api/v1/auth/register`, `POST /api/v1/auth/login`, health and the API docs are
public. Everything else needs `Authorization: Bearer <token>` from the login response.

Swagger UI: **http://localhost:8080/swagger-ui.html** (JSON at `/v3/api-docs`).
Postman: `postman/M2-courses.postman_collection.json` at the repository root (M2 endpoints).

## CRUD by module

What each module lets users create, read, update and delete. All paths need a login token unless marked Public.
Try any of them in Swagger: log in with `POST /api/v1/auth/login`, click **Authorize** and paste the `accessToken`.

### Users and login CRUD (M1, Kervin)

| CRUD | Request | Who |
| --- | --- | --- |
| **Create** | `POST /api/v1/auth/register`: new account (201) | Public |
| **Read** | `POST /api/v1/auth/login` returns the `accessToken`; `GET /api/v1/users/me` (own profile) | Public / logged in |
| **Read** | `GET /api/v1/admin/users?search=` (page of users); `GET /api/v1/admin/users/{userId}` | Admin |
| **Update** | `PUT /api/v1/admin/users/{userId}/roles` (replace roles) | Admin |
| **Delete** | `PATCH /api/v1/admin/users/{userId}/status`: deactivate or reactivate (soft delete; an inactive user can't log in) | Admin |

### Course CRUD (M2, Elizabeth)

| | Courses (`/api/v1/courses`) | Categories (`/api/v1/categories`) |
| --- | --- | --- |
| **Create** | `POST /api/v1/courses`: trainer or admin, saved as DRAFT (201). Objectives: `POST .../{id}/objectives`; prerequisites: `POST .../{id}/prerequisites` | `POST /api/v1/categories`: admin only, unique name (201) |
| **Read** | `GET /api/v1/courses` (catalogue: published only, search, category, pages); `GET /api/v1/courses/{id}` (one course with objectives and prerequisites); `GET /api/v1/courses/manage` (trainer: own courses, admin: all) | `GET /api/v1/categories`: everyone logged in, A–Z |
| **Update** | `PUT /api/v1/courses/{id}` (edit); `PATCH .../{id}/publish` and `.../archive` (status); `PUT .../{id}/trainer` (admin only) | `PUT /api/v1/categories/{id}`: admin only |
| **Delete** | `DELETE /api/v1/courses/{id}`: soft delete (204), a published course must be archived first. Also `DELETE .../objectives/{objectiveId}` and `.../prerequisites/{prerequisiteId}` | `DELETE /api/v1/categories/{id}`: admin only, soft delete, refused while courses use it |

Writes need the TRAINER or ADMIN role, and a trainer can change only their own courses (`NOT_COURSE_OWNER`).
Nothing is hard-deleted: delete sets `is_active = false`.
Full details, error codes and an example request flow: [`docs/m2/README-m2.md`](docs/m2/README-m2.md), section "CRUD".

### Content and progress CRUD (M3, Phillip)

| CRUD | Request | Who |
| --- | --- | --- |
| **Create** | `POST /api/v1/courses/{courseId}/modules`; `POST /api/v1/modules/{moduleId}/lessons`; `POST /api/v1/lessons/{lessonId}/resources` | Trainer, Admin |
| **Read** | `GET /api/v1/courses/{courseId}/content` (modules with their lessons, in order) | Learner, Trainer, Admin |
| **Read** | `GET /api/v1/learners/{learnerId}/courses/{courseId}/progress` and `.../completion` | Logged in |
| **Update** | `PUT /api/v1/modules/{moduleId}`; `PUT /api/v1/lessons/{lessonId}`; `PUT /api/v1/courses/{courseId}/modules/reorder` | Trainer, Admin |
| **Update** | `PUT /api/v1/learners/{learnerId}/lessons/{lessonId}/progress`; `POST .../lessons/{lessonId}/complete` | Learner, Trainer, Admin |
| **Delete** | `DELETE /api/v1/modules/{moduleId}`; `DELETE /api/v1/lessons/{lessonId}` (these remove the row) | Trainer, Admin |

### Enrolment and assessment CRUD (M4, Ashley)

| CRUD | Request | Who |
| --- | --- | --- |
| **Create** | `POST /api/v1/courses/{courseId}/enrollments` (enrol) | Learner |
| **Read** | `GET /api/v1/enrollments` (my enrolments); `GET /api/v1/enrollments/{enrollmentId}` | Learner |
| **Delete** | `DELETE /api/v1/enrollments/{enrollmentId}`: cancels the enrolment (soft delete, status CANCELLED) | Learner |
| **Create** | `POST /api/v1/courses/{courseId}/assessments`; `POST /api/v1/assessments/{assessmentId}/questions`; `POST /api/v1/questions/{questionId}/options` | Trainer |
| **Read** | `GET /api/v1/courses/{courseId}/assessments`; `GET /api/v1/assessments/{assessmentId}`; `GET .../questions`; `GET /api/v1/questions/{questionId}/options`; `GET /api/v1/trainer/assessment-courses` | Trainer |
| **Update** | `PUT /api/v1/assessments/{assessmentId}`; `PUT /api/v1/questions/{questionId}`; `PUT /api/v1/options/{optionId}`; `POST .../{assessmentId}/publish` and `.../close` | Trainer |
| **Delete** | `DELETE /api/v1/assessments/{assessmentId}` (soft delete, drafts only); `DELETE /api/v1/questions/{questionId}`; `DELETE /api/v1/options/{optionId}` (soft delete) | Trainer |
| **Create** | `POST /api/v1/assessments/{assessmentId}/attempts` (submit answers; scored by the server) | Learner |
| **Read** | `GET /api/v1/courses/{courseId}/learner-assessments`; `GET /api/v1/learner-assessments/{assessmentId}`; `GET /api/v1/attempts`; `GET /api/v1/attempts/{attemptId}` | Learner |
| **Read** | `GET /api/v1/assessments/{assessmentId}/results` (and `.../results/learners/{learnerId}`); `GET /api/v1/results/{attemptId}` | Trainer, Admin |
| **Read** | `GET /api/v1/admin/assessments` | Admin |

### Reviews CRUD (M5, Vladjimir)

| CRUD | Request | Who |
| --- | --- | --- |
| **Create** | `POST /api/v1/enrollments/{enrollmentId}/reviews`: rate and review a completed course (201) | Learner who owns the enrolment |
| **Read** | `GET /api/v1/enrollments/{enrollmentId}/review` (my review, any status) | That learner |
| **Read** | `GET /api/v1/courses/{courseId}/reviews` (published reviews); `GET /api/v1/courses/{courseId}/rating` (average and count) | Logged in |
| **Read** | `GET /api/v1/reviews/moderation-queue` | Admin |
| **Update** | `PATCH /api/v1/reviews/{reviewId}/moderation`: publish or hide a review | Admin |

There is no delete for reviews: an admin hides one instead.

### Notifications and reports (M6, Eoin)

| CRUD | Request | Who |
| --- | --- | --- |
| **Create** | No endpoint: the server creates notifications itself (when a learner enrols, when an assessment is published, and when an attempt is scored) | — |
| **Read** | `GET /api/v1/notifications` (my notifications, newest first) | Logged in |
| **Update** | `PATCH /api/v1/notifications/{id}/read` (mark as read, own notifications only) | Logged in |
| **Read** | `GET /api/v1/admin/reports/summary` (LMS totals) | Admin |

There is no delete for notifications.

## Tests

```powershell
.\mvnw.cmd clean verify
```

Pass looks like `Tests run: 991, Failures: 0, Errors: 0` and `BUILD SUCCESS`.
`verify` also runs JaCoCo: the build fails if line coverage is below **96%**.
The report is in `target/site/jacoco/index.html`.

Tests use the `test` profile (H2), so no MySQL is needed to run them.

## Troubleshooting

| Problem | Fix |
| --- | --- |
| `Port 8080 was already in use` | `Get-NetTCPConnection -LocalPort 8080 \| Select OwningProcess`, then `Stop-Process -Id <number>` |
| `Failed to determine a suitable driver class` / `DB_URL` errors | The environment variables are not set in this PowerShell window. Set them again. |
| `clean` fails with "could not delete target" | OneDrive or an editor is locking `target`. Pause OneDrive sync, close the IDE, delete `target`, try again. |
| Many tests fail with `Failed to load ApplicationContext` after switching Java versions | Old compiled classes are left in `target`. Run `clean verify`, not just `verify`. |
| Schema-validation error on start | Your local database is behind. Let Flyway run, or drop and recreate `lms`. |
