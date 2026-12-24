# identity-service (Module 1)

Owns users, roles and (from PR 2) token issuing: RS256 access tokens, JWKS and refresh tokens.
P3 home of the P2 Identity, Users & Roles module. Follows ADR 0001 (MySQL 8.4, CHAR(36) UUIDs,
common columns, UTC, Flyway per service, no root default).

## Status

PR 2 (this one): register, login, RS256 access tokens, JWKS and `/users/me`.
Admin endpoints come in PR 3 and refresh tokens in PR 4.

| PR | Scope |
|----|-------|
| 1 | Skeleton, `V1__baseline.sql`, `User` / `Role` / `UserRole`, repositories |
| 2 | RS256 signing, `/.well-known/jwks.json`, register, login (with lockout), `/users/me` |
| 3 | Admin user search, role and status changes, audit entries |
| 4 | Refresh token rotation, outbox events to `lms.identity.events` |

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
$env:JWT_PRIVATE_KEY_LOCATION = "file:C:/path/outside/the/repo/jwt_private.pem"
.\mvnw.cmd spring-boot:run
```

Without `JWT_PRIVATE_KEY_LOCATION` the service makes a new random key on every start (fine for
dev and tests, logs a warning). Make a key with
`openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out jwt_private.pem`.
Never commit the `.pem` file.

## Endpoints

| Method | Path | Auth | Result |
|--------|------|------|--------|
| POST | `/api/v1/auth/register` | public | 201 user (always LEARNER); 409 `EMAIL_TAKEN`; 400 `VALIDATION_FAILED` |
| POST | `/api/v1/auth/login` | public | 200 `{accessToken, tokenType, expiresIn, user}` (user = same fields as `/users/me`); 401 `INVALID_CREDENTIALS`; 423 `ACCOUNT_LOCKED`; 403 `ACCOUNT_INACTIVE` |
| GET | `/api/v1/users/me` | Bearer token | 200 own user (includes `active`); 401 no/bad token; 404 `USER_NOT_FOUND` |
| GET | `/api/v1/admin/users?search=&page=0&size=20` | ADMIN | 200 `{items, page, size, totalItems, totalPages}`; search matches email, first or last name; size capped at 100 |
| PATCH | `/api/v1/admin/users/{id}/status` | ADMIN | body `{active}`; 200 user; 409 `CANNOT_DEACTIVATE_SELF`; 404 `USER_NOT_FOUND` |
| PUT | `/api/v1/admin/users/{id}/roles` | ADMIN | body `{roles: [...]}`; 200 user; 400 `ROLES_REQUIRED`; 409 `CANNOT_REMOVE_OWN_ADMIN`; 404 `USER_NOT_FOUND` |
| GET | `/.well-known/jwks.json` | public | Public signing key(s) for the gateway and services |

Dev seed (local Docker only): with `DEV_SEED_ENABLED=true` and `DEV_SEED_PASSWORD` set, the
service creates 4 demo users with fixed ids (admin, 2 trainers, 1 learner). The ids are listed in
`infra/README.md` and `DevSeedRunner`. It is off by default.

Token contract (claims, kid, JWKS caching): see `docs/adr/0002-identity-token-contract.md`.
Errors all use the same body: `timestamp, status, code, message, path, traceId, fieldErrors`.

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
