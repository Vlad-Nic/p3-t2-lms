# infra: run the whole LMS with Docker Compose

Owner: Kervin (platform). Please ping me before changing anything in `infra/` or `.github/`.

| Container | Port inside Docker | From your PC |
|-----------|--------------------|--------------|
| api-gateway | 8080 | http://localhost:8080 (the only way in) |
| identity-service | 8081 | no |
| course-service | 8082 | no |
| content-service | 8083 | no |
| enrollment-assessment-service | 8084 | no |
| review-service | 8085 | no |
| notification-reporting-service | 8086 | no |
| mysql 8.4 | 3306 | 127.0.0.1:3307 (for MySQL Workbench) |
| kafka 3.9 (KRaft) | 9092 | no |

One MySQL server, one database and one user per service (ADR 0001), created by
`mysql/init/01-create-databases.sh` the first time the volume is made.

## Start (PowerShell)

```powershell
cd C:\Users\benoi\projects\p3-t2-lms\infra
Copy-Item .env.example .env
notepad .env
docker compose up --build -d
docker compose ps
```

Put your own passwords in `.env`. It is git-ignored: never commit it or paste it in chat.

## Dev seed users

identity-service creates these at start-up in Compose (`DEV_SEED_ENABLED=true`). They all use the
password `DEV_SEED_PASSWORD` from your `infra/.env`. Use the ids in other services' seed data.

| Role | id (`sub` in the token) | email |
|------|-------------------------|-------|
| ADMIN | `10000000-0000-4000-8000-000000000001` | admin@lms.local |
| TRAINER | `20000000-0000-4000-8000-000000000001` | trainer1@lms.local |
| TRAINER | `20000000-0000-4000-8000-000000000002` | trainer2@lms.local |
| LEARNER | `30000000-0000-4000-8000-000000000001` | learner1@lms.local |

Never turn the seed on outside local dev.

## Try it

```powershell
$body = '{"email":"ana@example.com","password":"s3cret-pass","firstName":"Ana","lastName":"Lima"}'
Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/v1/auth/register -ContentType application/json -Body $body
$login = Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/v1/auth/login -ContentType application/json -Body '{"email":"ana@example.com","password":"s3cret-pass"}'
Invoke-RestMethod -Uri http://localhost:8080/api/v1/users/me -Headers @{ Authorization = "Bearer $($login.accessToken)" }
```

## Useful

```powershell
docker compose logs -f api-gateway
docker compose up --build -d course-service
docker compose down
docker compose down -v
```

`down -v` also deletes the databases (the init script runs again next time).

## Gateway rules

- Every `/api/v1/**` call needs a valid identity-service token, except register, login and refresh.
- The gateway removes any `X-User-Id` / `X-User-Roles` sent by the client and sets them from the
  token. The `Authorization` header is passed on unchanged, so services can check the JWT too.
- Route table: `services/api-gateway/src/main/resources/application.yml`.
