# identity-service (Module 1)

Owns users, roles and (from PR 2) token issuing: RS256 access tokens, JWKS and refresh tokens.
P3 home of the P2 Identity, Users & Roles module. Follows ADR 0001 (MySQL 8.4, CHAR(36) UUIDs,
common columns, UTC, Flyway per service, no root default).

## Status

PR 1 (this one): foundation only. Database, entities, repositories and tests.
No REST endpoints and no security yet, so never expose it to real traffic.

| PR | Scope |
|----|-------|
| 1 | Skeleton, `V1__baseline.sql`, `User` / `Role` / `UserRole`, repositories |
| 2 | RS256 signing, `/.well-known/jwks.json`, register and login |
| 3 | Admin user search, role and status changes, audit entries |
| 4 | Refresh token rotation, lockout on login, outbox events to `lms.identity.events` |

## Test

Needs Java 25 and Docker Desktop running (Testcontainers starts MySQL 8.4).

```powershell
.\mvnw.cmd clean verify
```

Coverage gate: 95% line and branch (JaCoCo). Report in `target/site/jacoco/index.html`.

## Run locally

Create a MySQL 8.4 database `identity_db` with its own user, then set (never commit real values):

```powershell
$env:DB_URL = "jdbc:mysql://localhost:3306/identity_db"
$env:DB_USERNAME = "<identity-user>"
$env:DB_PASSWORD = "<password>"
.\mvnw.cmd spring-boot:run
```

Port 8081 (override with `PORT`). Health: `/actuator/health`, readiness: `/actuator/health/readiness`.

## Data owned (identity_db)

| Table | Purpose |
|-------|---------|
| `roles` | ADMIN, TRAINER, LEARNER, seeded by V1 with fixed UUIDs (`...0001`, `...0002`, `...0003`) |
| `users` | Email (stored lowercase, unique), BCrypt hash, names, phone, `status` ACTIVE/INACTIVE, lockout fields |
| `user_roles` | Which roles a user has; unique per user and role |
| `refresh_tokens` | SHA-256 hash only, 7-day expiry, rotation chain (`family_id`, `replaced_by`). Used from PR 4 |
| `audit_log` | One row per role or status change (NFR-017). No foreign keys on purpose. Used from PR 3 |

## Rules kept from P2

- Email is trimmed and lowercased; one account per email.
- Self-registration gives the LEARNER role.
- An admin cannot deactivate their own account (`CANNOT_DEACTIVATE_SELF`).
- An admin cannot remove their own ADMIN role (`CANNOT_REMOVE_OWN_ADMIN`).

New in P3: a user always keeps at least one role (`ROLES_REQUIRED`), and 5 wrong passwords in
a row lock the account for 15 minutes (design §4.9).

Other services store a user only by UUID. They never read `identity_db`; they get the user from
the JWT (`sub`, `roles`, `status` claims) once PR 2 lands.
