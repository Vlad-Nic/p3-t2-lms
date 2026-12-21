# LMS Microservices (`services/`)

Spring Boot 4.1.2 / Java 25 microservices for the Project 3 LMS platform. Each domain module (M1–M6) is an independently buildable Maven project with its own MySQL 8.4 database and Flyway migrations, fronted by a single `api-gateway`.

## Service Directory (Gateway + M1–M6)

| Module | Service | Owner | Port | Database | Gateway Path Prefixes | Details |
|---|---|---|---|---|---|---|
| **Gateway** | `api-gateway` | Shared / M1 | `8080` | *(stateless)* | `/api/v1/**` (single entry point) | [`api-gateway/README.md`](api-gateway/README.md) |
| **M1** | `identity-service` | Kervin Benoit | `8081` | `identity_db` | `/api/v1/auth/**`, `/api/v1/users/**`, `/api/v1/admin/users/**`, `/.well-known/jwks.json` | [`identity-service/README.md`](identity-service/README.md) |
| **M2** | `course-service` | Elizabeth Amin Fassler | `8082` | `course_db` | `/api/v1/courses/**` | [`course-service/README.md`](course-service/README.md) |
| **M3** | `content-service` | Phillip Niskanovic | `8083` | `content_db` | `/api/v1/courses/*/content`, `/api/v1/courses/*/modules/**`, `/api/v1/modules/**`, `/api/v1/lessons/**`, `/api/v1/learners/**` | *(application.yml)* |
| **M4** | `enrollment-assessment-service` | Ashley Metzler | `8084` | `enrollment_assessment_db` | `/api/v1/enrollments/**`, `/api/v1/courses/*/assessments/**`, `/api/v1/courses/*/learner-assessments/**`, `/api/v1/assessments/**`, `/api/v1/attempts/**`, `/api/v1/questions/**`, `/api/v1/learner-assessments/**` | [`enrollment-assessment-service/README.md`](enrollment-assessment-service/README.md) |
| **M5** | `review-service` | Vladjimir Nicolas | `8085` | `review_db` | `/api/v1/courses/*/rating`, `/api/v1/courses/*/reviews/**`, `/api/v1/enrollments/*/review`, `/api/v1/enrollments/*/reviews/**`, `/api/v1/admin/reviews/**` | [`review-service/README.md`](review-service/README.md) |
| **M6** | `notification-reporting-service` | Vladjimir Nicolas | `8086` | `notification_db` | `/api/v1/notifications/**`, `/api/v1/admin/reports/**` | [`notification-reporting-service/README.md`](notification-reporting-service/README.md) |

---

## Service Summaries

### API Gateway (`api-gateway`, port `8080`)
- Single public entry point built on Spring Cloud Gateway (WebFlux).
- Validates RS256 bearer access tokens against `identity-service` JWKS (`iss=lms-identity-service`, `aud=lms-api`, not expired) per ADR 0002.
- Strips any client-supplied `X-User-Id` / `X-User-Roles` headers, re-derives them from the verified token, and forwards `Authorization` unchanged.
- Public paths: `POST /api/v1/auth/register`, `POST /api/v1/auth/login`, `POST /api/v1/auth/refresh`, `GET /actuator/health`, and CORS preflight.
- Specific `/api/v1/courses/{id}/...` routes (M3, M4, M5) are ordered before M2's catch-all `/api/v1/courses/**`.

### M1 — Identity Service (`identity-service`, port `8081`, `identity_db`)
- **Responsibilities:** User registration, login with lockout protection (5 failed attempts -> 15 min lock), RS256 JWT signing, public JWKS publishing (`/.well-known/jwks.json`), user profiles (`/api/v1/users/me`), admin user/role/status management, audit logging, and refresh token rotation.
- **Tables owned:** `roles`, `users`, `user_roles`, `refresh_tokens`, `audit_log`.
- **Events:** Publishes identity lifecycle events to `lms.identity.events` (outbox).

### M2 — Course Service (`course-service`, port `8082`, `course_db`)
- **Responsibilities:** Course catalogue and category management, `DRAFT` -> `PUBLISHED` -> `ARCHIVED` lifecycle with optimistic locking (`version`), paged catalogue search, single-course lookup (`GET /api/v1/courses/{id}`) with trainer/admin visibility rules, ADR 0002 RS256 JWT validation, idempotent dev/test/stage seed scripts, and enrollment saga validation (`P3-SAG-002`).
- **Tables owned:** `categories`, `courses`, `outbox`, `processed_events`.
- **Messaging (Kafka):**
  - Produces `CoursePublished` and `CourseArchived` to `lms.course.events` (keyed by `courseId`) via transactional outbox + `@Scheduled` relay (`OutboxSchedulingConfig`).
  - Consumes `ValidateCourse` commands from `lms.saga.enrollment.commands`, records `processed_events` for idempotency, replies `CourseValidated` or `CourseRejected` on `lms.saga.enrollment.replies` (keyed by `enrollmentId`), and sends invalid wire messages to `lms.saga.enrollment.commands.DLT`.

### M3 — Content Service (`content-service`, port `8083`, `content_db`)
- **Responsibilities:** Ordered course modules and lessons, learning resource metadata, learner lesson progress, and course completion tracking.
- **Messaging (Kafka):** Configured topics for `content.module.created`, `content.lesson.added`, `content.progress.updated`, `content.lesson.completed`, and `content.course.completed`.

### M4 — Enrollment & Assessment Service (`enrollment-assessment-service`, port `8084`, `enrollment_assessment_db`)
- **Responsibilities:** Learner enrollments (orchestrating the enrollment validation saga with `course-service`), assessment authoring, question bank management, learner submissions, automated scoring, attempt history, and ADR 0002 RS256 JWT validation.
- **Tables owned:** `enrollments` (with generated `live_slot` partial unique constraint), `assessments`, `questions`, `attempts`, `outbox`, `processed_events`.
- **Messaging (Kafka):** Scheduled transactional outbox publisher with row locking and `FAILED` terminal state; consumes `CourseValidated` / `CourseRejected` replies on `lms.saga.enrollment.replies` with idempotent `processed_events` tracking, 3 retries, and `.DLT` recovery.

### M5 — Review Service (`review-service`, port `8085`, `review_db`)
- **Responsibilities:** Course ratings (1–5) and written reviews, one review per completed enrollment, paged visible reviews and course rating summaries, and admin moderation (`VISIBLE` / `HIDDEN`).
- **Tables owned:** `reviews`, `eligibility_projection` (populated from `EnrollmentCompleted` events), `processed_events`.

### M6 — Notification & Reporting Service (`notification-reporting-service`, port `8086`, `notification_db`)
- **Responsibilities:** In-app learner notifications (paged newest first, mark as read) and admin dashboard summary metrics.
- **Notification types:** `ENROLLMENT_CONFIRMED`, `ENROLLMENT_REJECTED`, `ASSESSMENT_GRADED`, `COURSE_ARCHIVED`, `REVIEW_POSTED`.
- **Tables owned:** `notifications`, `processed_events`, `report_snapshots`.

---

## Shared Architecture Contracts

1. **Database per Service (`docs/adr/0001-mysql-database-per-service.md`):**
   - MySQL 8.4, one isolated database and user per service, no cross-service foreign keys or direct table reads.
   - UUID primary keys stored as `CHAR(36)`, UTC `DATETIME(6)` timestamps, and per-service Flyway migrations (never edit a merged migration).
   - Seed scripts use fixed UUIDs + `INSERT IGNORE` and stay disabled unless explicitly turned on.
2. **Authentication & Authorization (`docs/adr/0002-identity-token-contract.md`):**
   - `identity-service` issues RS256 JWTs (`iss=lms-identity-service`, `aud=lms-api`, `sub=<userUuid>`, `roles`, `status=ACTIVE`) and exposes public keys at `/.well-known/jwks.json`.
   - `api-gateway` and resource services verify signatures against JWKS without sharing signing secrets.
3. **Asynchronous Messaging (`MSG-001`):**
   - Services write outgoing events to a local `outbox` table in the same transaction as state changes and relay them to Apache Kafka with retries and a `FAILED` state after max attempts.
   - Consumers record handled event IDs in `processed_events` for idempotency and route poison/exhausted messages to `<topic>.DLT`.
4. **Standard Error Response:**
   - All services return the shared `ApiError` JSON shape: `timestamp`, `status`, `code`, `message`, `path`, `traceId`, `fieldErrors`.

---

## Running the Full Stack (Docker Compose)

From the repository root, use `infra/docker-compose.yml` to start MySQL 8.4 (all 6 databases), Apache Kafka, all 6 microservices, and `api-gateway` on port `8080`:

```powershell
cd infra
copy .env.example .env
# Edit infra/.env with your local passwords (git-ignored)
docker compose up --build -d
