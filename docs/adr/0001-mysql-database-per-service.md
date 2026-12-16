# ADR 0001: One MySQL database per service (Java 25 / Spring Boot 4.1.2)

- **Status:** Accepted
- **Date:** 2026-12-11 (decision); written down 2026-12-14
- **Decided by:** Team 2
- **Applies to:** every service in `services/` (for example `course-service`, `review-service`)

## Context

The instructor's Project 3 design instructions gives each microservice its own database. Project 2 use one shared MySQL schema for all modules, with numeric ids and foreign keys between modules.

The team already knows MySQL from Project 2, so with the instructor's agreement we keep MySQL.
All the other data rules from the design stay the same.

## Decision

1. **Engine:** MySQL 8.4 (Testcontainers tests use the `mysql:8.4` image; local and deployed databases should run 8.4 too), not PostgreSQL.
   **Stack:** every service uses Java 25 and Spring Boot 4.1.2 (not the design's Java 21 / Boot 3.5).
   The Spring Cloud release used by the gateway and config-server must be one that supports Boot 4.1.
2. **One database per service,** named `<service>_db`, for example `course_db` and `review_db`.
   A service never reads or writes another service's database. It gets other services' data
   through their REST APIs or through Kafka events.
3. **No foreign keys across services.** A column that points at another service's data
   (for example `courses.trainer_id`) stores only the UUID. Foreign keys are allowed only
   between tables in the same database.
4. **UUID ids stored as `CHAR(36)`,** the 36-character text form
   (`3f1c2a9e-...`). Every service uses the same type, so ids match across services and stay
   readable in MySQL Workbench, logs and seed files.
5. **Common columns on every table:** `id`, `created_at`, `updated_at`, `created_by`, `version`.
   - Times are stored in UTC as `DATETIME(6)` (microseconds). Java truncates times to
     microseconds before saving, so a value read back equals the value written.
   - `version` is used for optimistic locking (JPA `@Version`).
6. **Flyway per service:** each service has its own chain in
   `services/<service>/src/main/resources/db/migration`, starting at `V1__baseline.sql`.
   The Project 2 V1–V10 chain is not reused. A merged migration is never edited, not even a comment:
   changes go in a new `V2__...`, `V3__...` file.
7. **Kafka tables:** services that publish events get an `outbox` table; services that consume
   events get a `processed_events` table. Each service adds them in a later migration when it needs them.
8. **Tests run on real MySQL** through Testcontainers. No H2.
9. **Seed data:** `db/seed/data-{dev,test,stage}.sql` with fixed UUIDs and `INSERT IGNORE`
   (safe to rerun), loaded only when `app.seed.enabled=true`.
10. **Credentials:** `DB_URL`, `DB_USERNAME` and `DB_PASSWORD` come from the environment
    (later from config-server). There is no `root` default; each service gets its own database user.

## Consequences

- Each service can change its own tables without breaking other services.
- Data that used to be a join (for example the trainer's name on a course) now needs an API call,
  an event, or a stored copy. Each service owner decides which, per case.
- Without cross-service foreign keys, a stored UUID can point at something that no longer exists.
  Services must handle "not found" from other services.
- `CHAR(36)` takes more space than `BINARY(16)`. At our data size this doesn't matter, and readability wins.
- Developers and CI need Docker for the tests.

## Alternatives considered

- **MySQL:** not chosen. The team's experience and the Project 2 tooling are MySQL.
- **Keep one shared database (Project 2 style):** not chosen. It breaks service independence, which is the goal of Project 3.
- **UUIDs as `BINARY(16)`:** smaller and faster, but unreadable without conversion functions. Not chosen.
