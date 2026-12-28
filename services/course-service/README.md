# course-service (Module 2)

Spring Boot 4.1.2 / Java 25 microservice owning the LMS course catalogue and categories (`course_db`).

## Responsibilities
- Course lifecycle: create `DRAFT`, edit with optimistic locking (`version`), `publish()`, and `archive()`.
- Catalogue search: paged, sorted filtering of `PUBLISHED` courses by keyword and category.
- Single-course lookup (`GET /api/v1/courses/{id}`): supports `enrollment-assessment-service` ownership checks (`id`, `trainerId`) while keeping `DRAFT` and `ARCHIVED` courses restricted to the assigned trainer or an `ADMIN`.
- Transactional outbox: atomically publishes `CoursePublished` and `CourseArchived` events to `lms.course.events` (keyed by `courseId`).
- Enrollment saga participant (`P3-SAG-002`): consumes `ValidateCourse` commands from `lms.saga.enrollment.commands`, records `processed_events` for idempotency, replies `CourseValidated` or `CourseRejected` on `lms.saga.enrollment.replies` (keyed by `enrollmentId`), and routes invalid wire messages to `lms.saga.enrollment.commands.DLT`.

## REST API (`/api/v1/courses`)
All endpoints require a valid RS256 bearer JWT issued by `identity-service` (ADR 0002).

| Method & Path | Access | Behavior |
| --- | --- | --- |
| `GET /api/v1/courses` | `LEARNER`, `TRAINER`, `ADMIN` | Paged search over `PUBLISHED` courses (`q`, `categoryId`, `page`, `size`, `sort`). |
| `GET /api/v1/courses/manage` | `TRAINER`, `ADMIN` | Paged list in every status (`page`, `size`). Trainers see their own courses, admins see all. |
| `GET /api/v1/courses/{id}` | Authenticated | `PUBLISHED`: any reader. `DRAFT`/`ARCHIVED`: owning trainer or `ADMIN` only (others get `403`). Missing: `404`. |
| `POST /api/v1/courses` | `TRAINER`, `ADMIN` | Creates a `DRAFT` course (`201 Created`). Trainers can only assign themselves; admins can assign any trainer. |
| `PUT /api/v1/courses/{id}` | Owning `TRAINER`, `ADMIN` | Updates course details with optimistic locking (`version`); returns `409 CONCURRENT_UPDATE` on stale version. |
| `DELETE /api/v1/courses/{id}` | Owning `TRAINER`, `ADMIN` | Soft-deletes a `DRAFT` or `ARCHIVED` course (`204`); `PUBLISHED` returns `409 COURSE_PUBLISHED`. |
| `PATCH /api/v1/courses/{id}/publish` | Owning `TRAINER`, `ADMIN` | Transitions `DRAFT` -> `PUBLISHED`, sets UTC `publishedAt`, and writes `CoursePublished` to `outbox`. |
| `PATCH /api/v1/courses/{id}/archive` | Owning `TRAINER`, `ADMIN` | Transitions `PUBLISHED` -> `ARCHIVED` and writes `CourseArchived` to `outbox`. |

## REST API (`/api/v1/categories`)

| Method & Path | Access | Behavior |
| --- | --- | --- |
| `GET /api/v1/categories` | `LEARNER`, `TRAINER`, `ADMIN` | Paged list, A-Z (`page`, `size`). |
| `POST /api/v1/categories` | `ADMIN` | Creates a category (`201`); duplicate name returns `409 CATEGORY_EXISTS`. |
| `DELETE /api/v1/categories/{id}` | `ADMIN` | Deletes an unused category (`204`); otherwise `409 CATEGORY_IN_USE`. |
| `PUT /api/v1/categories/{id}` | `ADMIN` | Renames or edits it; `404 CATEGORY_NOT_FOUND`, `409 CATEGORY_EXISTS`. |

## Database & Seed Data (ADR 0001)
- Engine: MySQL 8.4 (`course_db`), UUID primary keys as `CHAR(36)`, UTC `DATETIME(6)` timestamps, no cross-service foreign keys.
- Flyway migrations (`src/main/resources/db/migration/`):
  - `V1__baseline.sql`: `categories` and `courses` tables + catalogue/trainer indexes.
  - `V2__messaging_tables.sql`: `outbox` and `processed_events` tables (matching M4's `MSG-001` contract).
- Idempotent seed scripts (`src/main/resources/db/seed/data-{dev,test,stage}.sql`):
  - Disabled by default (`APP_SEED_ENABLED=false`).
  - Uses fixed UUIDs + `INSERT IGNORE` and Kervin's fixed dev trainer IDs (`20000000-0000-4000-8000-000000000001`, `20000000-0000-4000-8000-000000000002`).

## Environment Variables

| Variable | Default | Purpose |
| --- | --- | --- |
| `DB_URL` | `jdbc:mysql://localhost:3306/course_db` | MySQL connection URL for `course_db` |
| `DB_USERNAME` | *(required — no root default)* | MySQL username (`course_user` in Compose) |
| `DB_PASSWORD` | *(empty)* | MySQL password |
| `JWT_ISSUER` | `lms-identity-service` | Expected JWT `iss` claim (ADR 0002) |
| `JWT_AUDIENCE` | `lms-api` | Expected JWT `aud` claim (ADR 0002) |
| `JWKS_URI` | `http://identity-service:8081/.well-known/jwks.json` | RS256 public JWKS endpoint |
| `KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` | Kafka broker address (`kafka:9092` in Compose) |
| `KAFKA_LISTENER_ENABLED` | `false` | Set `true` in Compose/runtime to start the `ValidateCourse` listener |
| `OUTBOX_MAX_ATTEMPTS` | `4` | Max delivery attempts before marking an outbox row `FAILED` |
| `OUTBOX_RETRY_DELAY_MS` | `1000` | Backoff delay between outbox publish retries |
| `APP_SEED_ENABLED` | `false` | Set `true` in dev/test/stage to run `db/seed/data-${APP_SEED_ENV}.sql` |
| `APP_SEED_ENV` | `dev` | Seed dataset (`dev`, `test`, or `stage`) |

## Local Verification (Windows PowerShell, Java 25 + Docker Desktop)
Make sure Docker Desktop is running (Testcontainers starts real MySQL 8.4 and Apache Kafka containers) and JDK 25 is active:

```powershell
cd services\course-service
$env:JAVA_HOME = "C:\Program Files\Java\jdk-25.0.4.1"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
.\mvnw.cmd verify
