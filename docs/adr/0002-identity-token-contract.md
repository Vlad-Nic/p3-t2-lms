# ADR 0002: Identity token contract (RS256 + JWKS)

Status: Accepted
Date: 2026-12-19
Owner: Kervin (M1, identity-service and platform)

## Context

In P2 the monolith signed and checked its own JWTs with one shared HS256 secret. In P3 every
service and the gateway must check tokens, and sharing one secret with all of them means any
service could also forge tokens. We need one format that every module can rely on.

## Decision

identity-service is the only service that signs tokens. Everyone else checks them with its
public key.

### Access token

- Algorithm RS256, lifetime 15 minutes.
- Header `kid` = RFC 7638 thumbprint of the public key.

| Claim | Value |
|-------|-------|
| `iss` | `lms-identity-service` |
| `aud` | `lms-api` |
| `sub` | user UUID (string) |
| `email` | lowercase email |
| `roles` | JSON array, uppercase, no `ROLE_` prefix, e.g. `["LEARNER"]` |
| `status` | `ACTIVE` (inactive users get no token) |
| `jti` | random UUID per token |
| `iat`, `exp` | seconds since epoch |

### Public keys

- `GET http://identity-service:8081/.well-known/jwks.json` (public, no auth).
- Clients outside the Docker network (P4) use the gateway: `http://localhost:8080/.well-known/jwks.json`.
- Consumers cache it about 5 minutes and refetch when they see an unknown `kid`.
- The private key is a PKCS#8 PEM file mounted from a secret (`JWT_PRIVATE_KEY_LOCATION`).
  It is never committed. With no file set, a random key is made at start-up (dev/tests only).

### Checking a token (gateway and every service)

1. Signature with the JWKS key matching `kid`.
2. `iss` = `lms-identity-service`, `aud` contains `lms-api`, `exp` not passed.
3. Map `roles` to Spring authorities `ROLE_<name>`; the principal name is `sub`.

Spring setup in each service:

```yaml
spring:
  security:
    oauth2:
      resourceserver:
        jwt:
          jwk-set-uri: http://identity-service:8081/.well-known/jwks.json
          issuer-uri: # leave empty; check iss with a validator instead (no discovery endpoint)
```

plus a `JwtRolesConverter` like the one in identity-service and an audience validator.

### Gateway headers

After checking the token, the gateway forwards `X-User-Id` (= `sub`) and `X-User-Roles`
(comma-separated). It removes these headers from incoming requests first so a client cannot
fake them. Services still check the JWT themselves (design §3.4); the headers are a convenience.

### Refresh tokens (PR 4)

Opaque random value, 7 days, stored only as SHA-256 hash, rotated on every use at
`POST /api/v1/auth/refresh`. Reusing an old one revokes the whole family.

## Consequences

- No shared secret: a compromised content- or review-service cannot mint tokens.
- Key rotation is possible: publish the new key in JWKS, start signing with it, drop the old one
  after the longest token lifetime.
- Role or status changes take effect at the next login or refresh (at most 15 minutes).
- Every service gets a startup dependency on identity-service being reachable for JWKS (cached
  after first fetch).
