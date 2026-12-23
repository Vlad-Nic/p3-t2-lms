# Local cross-service integration (M4)

Run this on a disposable development Compose stack, not production. The script makes real HTTP requests through the gateway and uses the actual service-to-service HTTP clients, Kafka publishers/listeners and databases. No mock consumer, SQL status update, or fake AI model is used. It does not delete data or reset volumes. All created test data persists.

## Prerequisites

- The development branch contains the approved M2 scheduled outbox relay, the course validation handler, M3 post-commit completion publisher, M4 lifecycle and AI PRs, and the Compose integration flags.
- Start Docker Desktop. In `infra`, retain your local git-ignored `.env` including DEV_SEED_PASSWORD. Run `docker compose up --build -d` and `docker compose ps`. All business services must be running; wait for initialization and seed data.
- M2: KAFKA_LISTENER_ENABLED=true, APP_SEED_ENABLED=true, APP_SEED_ENV=dev; its approved relay uses the listener flag as its default.
- M4: ENROLLMENT_REQUESTS_ENABLED, COURSE_REPLIES_ENABLED, CONTENT_COMPLETION_ENABLED and COURSE_LIFECYCLE_ENABLED are true in Compose; OUTBOX_ENABLED and SAGA_TIMEOUT_ENABLED stay true.
- M5: ENROLLMENT_EVENTS_ENABLED=true and the outbox relay enabled.
- Provision topics and corresponding DLTs before making requests; all need 3 partitions with RF=1 locally. See MSG-001. Leave AI disabled unless the actual content contract and provider are ready.
- Use Java 25 and Docker Desktop for the normal M4 `mvn clean verify` separately. The script is a live-stack smoke test, not a replacement for JaCoCo.

## Demo: published and draft seed courses

From repository root, using PowerShell:

```powershell
& .\services\enrollment-assessment-service\scripts\Test-CrossServiceIntegration.ps1
```

Enter the local DEV_SEED_PASSWORD when prompted (hidden). The script never outputs a bearer token. It validates the exact seed identities and checks that the seeded courses have their original statuses.

| Seed course | ID | Expected |
|---|---|---|
| Spring Boot Microservices (trainer1) | 21000000-0000-4000-8000-000000000001 | HTTP 202 PENDING -> CONFIRMED |
| Kafka Sagas and Outbox Patterns (trainer2) | 21000000-0000-4000-8000-000000000004 | HTTP 202 PENDING -> REJECTED, COURSE_NOT_PUBLISHED |

The learner's token is used for both requests, even though the draft is not visible in the learner catalogue. Trainer2 verifies the draft course before the request. The script polls the returned enrollment ID, asserts the exact rejection reason (VALIDATION_TIMEOUT is **not a pass**), checks M3's enrollment access, and tests duplicate and unauthenticated requests. A published seed already enrolled by learner1 makes this demo fail before writing another live enrollment; use a clean disposable demo environment or FullFlow. Do not delete shared volumes to get another demo.

### Full integration regression

```powershell
& .\services\enrollment-assessment-service\scripts\Test-CrossServiceIntegration.ps1 -FullFlow
```

Creates a uniquely named course under trainer1 and a required lesson, manually publishes a quiz, checks non-owner and unenrolled access, enrolls learner1, submits and grades the quiz, checks review denial before completion, completes the lesson, polls M4 for COMPLETED, verifies read access and rejection of new quiz attempts, then polls M5 review creation for eligibility propagation. Finally archives this dedicated course, verifies the M4 COURSE_ARCHIVED gate and preservation of completed enrollment history. It leaves the test course archived and its data intact. It does not modify the seeded courses.

## Contract review against development + approved M2 relay diff

| Boundary | Status in source |
|---|---|
| M1 -> gateway/M4 | RS256, issuer, audience, UUID subject, Bearer forwarding aligned. |
| M4 <-> M2 | Actual command/reply handlers agree on topic, enrollmentId key, sagaId/courseId, envelope, and rejection reason. M2's approved scheduled relay also publishes archive/published events without waiting for an incoming command. |
| M4 -> M2 REST | Course lookup returns id and trainerId; authenticated course client forwards original JWT. |
| M3 -> M4 REST | GET /api/v1/courses/{courseId}/enrollments/me matches; CONFIRMED and COMPLETED allow read access. |
| M3 -> M4 event | Flat CourseCompleted matches learnerId key and occurredAt. Producer now uses AFTER_COMMIT; direct async Kafka send is still not a transactional outbox. Same timestamp deduplicates; changed timestamp cannot complete an already-completed enrollment again. |
| M4 -> M5 | EnrollmentCompleted envelope, learnerId key and completedAt match Review's decoder and eligibility projection. |
| M4 -> M6 | Events are produced, but no Kafka notification listener was found in this snapshot. Confirm with owner; notification/reporting REST alone does not verify event consumption. |
| M4 -> M3 AI | Internal lesson endpoint still lacks courseId and bodyText authoring support. Keep AI disabled; do not bypass ownership checks. |

No production Java changes are needed for the matching contracts above. Runtime outcomes still require running the script and inspecting logs. M6 and live AI are explicitly not claimed as verified.

## Troubleshooting

- 503 ENROLLMENT_REQUESTS_DISABLED: verify flags have reached the M4 container and rebuild it.
- REJECTED with VALIDATION_TIMEOUT: check M2 listener and relay, Kafka topics and M4 listener. Confirm exactly COURSE_NOT_PUBLISHED for a draft.
- 409 DUPLICATE_ENROLLMENT: existing live enrollment; no data was deleted.
- Completion remains CONFIRMED: inspect M3 post-commit producer and M4 completion listener logs; check content.course.completed / DLT. Inspect M5 if review stays forbidden.
- Archive remains DUPLICATE_ENROLLMENT: check M2 scheduled relay and M4 course lifecycle listener.
- 401: seed password or expired token; rerun to get fresh tokens. Do not share credentials.
- 403 on the owner path: inspect actual course lookup, forwarded token and gateway routing.

From infra: `docker compose logs --tail=100 course-service content-service enrollment-assessment-service review-service`.
Do not send raw secrets, JWTs or database credentials with logs.

### Integration Verification Results

The full cross-service integration flow passed for Modules
1–3, 4, and 5 using a temporary local database workaround.

Known dependency:
- M3 does not currently populate course_ref, causing module
  creation to fail with fk_course_module_course.
- Temporarily inserting the course reference allowed the
  remaining integration tests to pass.
- The permanent fix belongs to M3.

Live Spring AI generation and M6 notification consumption
remain unverified.
