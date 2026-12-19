# api-gateway

The single entry point (port 8080). Spring Cloud Gateway (WebFlux) 2025.1.4 on Spring Boot 4.1.2.

- Checks the access token: RS256 signature with identity-service's JWKS, `iss=lms-identity-service`,
  `aud=lms-api`, not expired (ADR 0002).
- Public: `POST /api/v1/auth/register|login|refresh`, `GET /actuator/health`, CORS preflight.
- Removes client-sent `X-User-Id` / `X-User-Roles`, then sets them from the token
  (`sub`, roles comma-separated). Passes `Authorization` on unchanged.
- Routes by path to the six services. Specific `/courses/{id}/...` routes come before
  course-service's catch-all. Add new paths in `application.yml` and in `GatewayRoutingTest`.

## Test

```powershell
.\mvnw.cmd clean verify
```

No Docker needed: the tests start six tiny fake services in the JVM. Coverage gate 95%.
