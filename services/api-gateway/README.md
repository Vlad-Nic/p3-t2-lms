# api-gateway

The single entry point (port 8080). Spring Cloud Gateway (WebFlux) 2025.1.4 on Spring Boot 4.1.2.

- Checks the access token: RS256 signature with identity-service's JWKS, `iss=lms-identity-service`,
  `aud=lms-api`, not expired (ADR 0002).
- Public: `POST /api/v1/auth/register|login|refresh`, `GET /actuator/health`,
  `GET /.well-known/jwks.json` (public keys, used by P4), CORS preflight.
- Removes client-sent `X-User-Id` / `X-User-Roles`, then sets them from the token
  (`sub`, roles comma-separated). Passes `Authorization` on unchanged.
- Sends `/api/v1/ask`, `/api/v1/documents/**` and `/api/v1/reindex` to the P4 assistant
  (`ASSISTANT_URL`, 120 s timeout). P3 works normally when P4 is not running.
- Routes by path to the six services. Specific `/courses/{id}/...` routes come before
  course-service's catch-all. Add new paths in `application.yml` and in `GatewayRoutingTest`.

## Test

```powershell
.\mvnw.cmd clean verify
```

No Docker needed: the tests start seven tiny fake services in the JVM. Coverage gate 95%.
