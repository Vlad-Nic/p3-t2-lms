# Enrollment and Assessment Service (Module 4)

Standalone Spring Boot service with assessment APIs, JWT security and messaging persistence.

## Requirements

Java 25, Maven, Docker Desktop running. Follows ADR 0001 (MySQL 8.4,
UUIDs stored as CHAR(36), per-service Flyway, UTC, no shared DB access).

From this directory, run:

```powershell
mvn clean verify
```

The tests automatically start an isolated MySQL 8.4 container and apply the
Flyway migrations. The Kafka integration test also starts an isolated
Apache Kafka 4.0.0 broker (KRaft) using Testcontainers. No local database,
running Kafka service, Compose stack or credentials are required for tests.
The first run downloads the MySQL and Kafka images.
Both line and branch JaCoCo gates are 95%; the bootstrap main method is
excluded from the gate, matching course-service. The report is under
`target/site/jacoco/index.html`.

To run the service outside tests, provision a separate MySQL 8.4 database
named `enrollment_assessment_db` and a dedicated user, then set DB_URL, DB_USERNAME and
DB_PASSWORD locally (do not commit credentials). The default port is 8084
unless PORT is set. Health and readiness are at /actuator/health and
/actuator/health/readiness.

For local runs outside Docker, with identity-service reachable at localhost:8081,
set the JWKS URL before launching the service (PowerShell):

```powershell
$env:JWT_ISSUER = "lms-identity-service"
$env:JWKS_URI = "http://localhost:8081/.well-known/jwks.json"
```

Inside Docker Compose the default JWKS URI uses the identity-service DNS name.
The issuer stays the same in both environments.

## Transactional outbox publisher

The scheduled publisher is enabled by default. It scans due NEW events in
bounded batches, locks each row in a separate database transaction, rechecks
its eligibility, and waits for Kafka acknowledgment before marking it SENT.
Configure the broker and ensure MSG-001 topics are provisioned before
generating real events; local runs without Kafka can disable the relay.

| Environment variable | Default | Purpose |
| --- | --- | --- |
| KAFKA_BOOTSTRAP_SERVERS | localhost:9092 | Kafka broker address |
| OUTBOX_ENABLED | true | Enable scheduled publication |
| OUTBOX_BATCH_SIZE | 20 | Maximum candidates per poll |
| OUTBOX_POLL_DELAY_MS | 1000 | Delay between completed polls |
| OUTBOX_RETRY_DELAY_MS | 5000 | Delay after a failed send |
| OUTBOX_ACK_TIMEOUT_MS | 15000 | Maximum wait for the send future (after send returns) |
| OUTBOX_MAX_ATTEMPTS | 4 | Initial send plus three retries |

Kafka producer metadata/buffer blocking is bounded to 5 seconds, request
timeout to 5 seconds, and delivery timeout to 10 seconds. Leave the outbox
ack timeout above the producer delivery timeout for ordinary operation.
Exhausted events are retained as FAILED for investigation and excluded from
the pending-event scan. In normal operation a second publisher cannot send
the same locked row concurrently; a crash or uncertain acknowledgment can
still cause duplicate delivery. Consumer idempotence is required. Delayed
retries may reorder events; consumers must not assume global or strict
business-event order.

The test suite disables background outbox publishing and exercises the
publisher explicitly.
## Kafka course-reply consumer

The listener handles MSG-001 CourseValidated and CourseRejected replies on
`lms.saga.enrollment.replies`. It remains disabled by default. Enable
`COURSE_REPLIES_ENABLED=true` only when the course-service consumer/reply
producer is ready and the source and matching-partition `.DLT` topics exist.
The implemented EnrollmentSagaService is the real CourseReplyHandler.
Startup continues to reject enabling the listener without a handler.

A validated reply is claimed under the logical consumer name
`enrollment-saga-replies` in the same database transaction as the handler,
using system audit attribution (replies do not carry a user ID). Duplicate
events are skipped. Exceptions roll back both the claim and the workflow;
Kafka redelivery invokes a fresh transaction, including on MySQL deadlocks.
Offsets are committed after successful processing (or acknowledged DLT recovery)
using RECORD acknowledgment mode and disabled auto commit.

The default error handler allows three retries after the initial delivery
(`KAFKA_CONSUMER_RETRY_DELAY_MS`, default 1000 ms). Invalid wire messages
go directly to the source topic's `.DLT`; exhausted retryable failures go
there after retries. DLT publication requires broker acknowledgment. If it
fails, the source offset must not advance. Do not assume exactly-once DLT
delivery. The DLT is retained for investigation; no automatic replay is enabled.

The EnrollmentSagaIntegrationTest drives the real business handler with
simulated replies through CourseReplyProcessor and a real isolated MySQL.
KafkaMessagingIntegrationTest explicitly starts the listener with a primary
test-only handler and provisions isolated source, publication,
and DLT topics (three partitions, replication factor one). It verifies broker
publication and rejection, redelivery and deduplication, offsets after
successful transactions, recovery after a simulated deadlock, and DLT
publication after malformed or exhausted messages. The existing mocked
tests separately cover failed DLT recovery and acknowledgment timeouts.

Run only the broker integration test while developing:

```powershell
mvn "-Dtest=KafkaMessagingIntegrationTest" test
```

Run `mvn clean verify` afterwards to execute the entire test suite and the
unchanged 95% line and branch coverage gates.

## Baseline schema decisions

- `enrollments`, `assessments`, `questions`, `attempts` are the four core
  tables. Foreign keys only connect local tables.
- The generated `live_slot` column implements the design's partial unique
  constraint in MySQL. Pending, confirmed and completed enrollments occupy
  the unique learner/course slot; rejected and cancelled ones do not.
- Questions and attempts store JSON arrays (MySQL JSON instead of PostgreSQL
  JSONB). Exact payload shape and validation will be defined as entities and
  DTOs migrate.
- Retained CANCELLED, CLOSED, descriptions, question points, maximum scores
  and assessment/question soft deletion to support existing Project 2
  behaviors. Question status DRAFT/APPROVED supports later AI review.
- V2 adds outbox and processed_events; V3 adds the FAILED outbox status.
  V4 adds saga_state and the enrollment request/reply workflow; V5 adds durable validation deadlines and FAILED timeout status.
- Never edit a merged migration; add a new numbered migration instead.

The original backend/ and frontend/ are untouched.

## Enrollment saga (Stages 6B–6C)

The API uses American spelling and UUID strings, matching MSG-001 and the gateway.
There is no learner ID in the request: it comes from the verified JWT subject.

| Method and path | Role | Response |
| --- | --- | --- |
| POST /api/v1/courses/{courseId}/enrollments | LEARNER | 202 with PENDING and Location header, or 409 for a live enrollment |
| GET /api/v1/enrollments/{id} | Owner LEARNER or ADMIN | 200 with current status, 403 for a different learner, 404 when absent |
| GET /api/v1/enrollments | LEARNER | 200 with caller's enrollment history, newest first |

Response example (illustrative IDs):

```json
{
  "enrollmentId": "f148ab41-8ed8-4a73-9ab4-4892dff3cc39",
  "learnerId": "30000000-0000-4000-8000-000000000001",
  "courseId": "89af736b-1d66-4576-bf80-8825a9575431",
  "status": "PENDING",
  "rejectionReason": null,
  "requestedAt": "2026-12-20T12:00:00Z",
  "decidedAt": null
}
```

Clients must poll the Location until CONFIRMED or REJECTED; a 202 is not
confirmation. A new request is allowed after rejection. Cancellation, completion
and assessment-event emission are not added by this batch. Coordinate frontend
changes for UUIDs, PENDING, CONFIRMED, REJECTED and polling.

The request transaction inserts a PENDING enrollment, a saga in VALIDATING
(the command is durably queued, not necessarily delivered), and the
EnrollmentRequested and ValidateCourse outbox events. STARTED and the
transition to VALIDATING collapse into this single transaction; likewise
compensation is one local atomic rejection, so there is no persisted intermediate
COMPENSATING state. The saga's ADR-style id is the wire sagaId.
The existing MySQL live_slot unique constraint is authoritative even for concurrent
requests. A duplicate returns 409; unrelated database errors are not converted
to duplicates. No synchronous course HTTP call is made by the enrollment saga.

The reply transaction checks the correlated saga, enrollment and course IDs,
locks the saga, and atomically decides the enrollment, saga and outcome event.
A terminal saga ignores subsequent correctly correlated replies even if they
have a different event ID. Unknown or mismatched replies are invalid messages.
Rejection reasons must be nonblank and at most 255 Java characters to fit the
enrollment column, otherwise the reply is invalid. Outcome events retain the
original learner as audit creator (the system claim still uses system).

**Rollout:** Enrollment creation is deliberately disabled by default
(`ENROLLMENT_REQUESTS_ENABLED=false`, returns 503), while read endpoints are
available. Do not enable real requests until the gateway route, course consumer,
reply listener and the timeout worker are deployed. For an isolated dev
test only, after provisioning topics and arranging a course responder, enable
both `COURSE_REPLIES_ENABLED=true` and `ENROLLMENT_REQUESTS_ENABLED=true`.
Compose must pass environment variables to the service; merely adding variables
to infra/.env does not automatically do that. Coordinate with the platform owner.
No changes to shared Compose/gateway configuration are included here.

Run the new saga tests (Docker Desktop must be running):

```powershell
mvn "-Dtest=EnrollmentSagaIntegrationTest,EnrollmentApiIntegrationTest,EnrollmentControllerTest,EnrollmentSagaConstraintTest,EnrollmentSagaTest" test
mvn clean verify
```

The full build retains the existing 95% coverage gates. The broker infrastructure
test uses its original isolated handler; the real saga workflow is tested through
the transaction processor with simulated messages. Stage 6C also adds a real
broker contract test using the production outbox and reply listener, with an
explicitly simulated course responder. Actual cross-service validation remains
pending until Module 2 implements its consumer and reply producer.

## Saga timeouts and recovery (Stage 6C)

V5 extends the existing saga_state table without changing previous migrations.
Each new saga stores a deadline (request time plus the configured timeout) and
its original request trace ID. Existing rows are backfilled using created_at
plus 30 seconds and the saga ID without hyphens as a stable fallback trace ID.
The default deadline is 30 seconds; changing the configuration only affects
new requests. The timeout budget starts when the request begins, including
time awaiting outbox publication, not when Kafka acknowledges the command.

| Environment variable | Default | Meaning |
| --- | --- | --- |
| SAGA_VALIDATION_TIMEOUT_MS | 30000 | Time allowed for a new enrollment |
| SAGA_TIMEOUT_ENABLED | true | Run the expiry worker (keep enabled when requests are enabled) |
| SAGA_TIMEOUT_BATCH_SIZE | 20 | Maximum candidates per poll |
| SAGA_TIMEOUT_POLL_DELAY_MS | 1000 | Delay between completed polls |

The scheduled worker scans only due VALIDATING sagas, in bounded batches.
Each expiration uses an independent transaction, acquires the same saga row
lock as the reply handler, and rechecks the deadline and status after locking.
On expiry, the transaction records enrollment REJECTED, saga FAILED, and
queues one EnrollmentRejected event with reason VALIDATION_TIMEOUT and the
original request trace. The MySQL live enrollment slot is released so a learner
can retry. The reply handler enforces the same deadline independently of the
worker: a valid reply processed at or after the deadline triggers the same
timeout transaction. First committed terminal decision wins, including across
replicas; later correlated replies cannot reopen or change it.

If a timeout transaction fails, it rolls back all three changes and is picked
up again on the next poll. One failed candidate does not roll back other
candidates. A persistently failing row needs investigation; monitor warning
logs and FAILED/overdue sagas. The polling interval is not a strict completion
SLA; database outages, backlog, scheduler delay and lock contention can delay
expiry. Two scheduler threads prevent a slow outbox polling batch from
directly blocking the timeout task. No Kafka call is made inside an expiry
transaction; the existing relay handles delivery and retry independently.
Previously queued ValidateCourse commands may still be delivered after expiry;
course validation must be read-only, and their late replies are ignored.
No automatic replay of FAILED outbox events or expired sagas is introduced.

Enrollments remain disabled in regular Compose runs until Module 2 delivers
the real responder and the team elects to enable both rollout flags. For an
isolated timeout-only demo, the platform owner can temporarily pass
ENROLLMENT_REQUESTS_ENABLED=true while COURSE_REPLIES_ENABLED=false and leave
the timeout worker enabled; POST should return 202 then GET should report
REJECTED/VALIDATION_TIMEOUT after the deadline. This is not a successful
enrollment demo. Do not enable normal enrollment traffic until confirmation
through actual course-service replies is verified. No admin-wide list API
is added; GET /enrollments stays learner-only.

Tests (Docker Desktop required):

```powershell
mvn "-Dtest=SagaTimeoutIntegrationTest,SagaTimeoutWorkerTest,EnrollmentSagaTest,EnrollmentSagaKafkaIntegrationTest" test
mvn clean verify
```

The Testcontainers broker test publishes the real ValidateCourse command,
reads its payload as a synthetic course responder, sends validated/rejected
replies to Kafka, and checks real listener processing and outcome publication.
It uses a longer test-only deadline to avoid slow Docker false timeouts.
Separate MySQL tests exercise the default deadline, timeout rollback/recovery,
concurrent expiry and late replies without sleeping for 30 seconds.
Test background workers are disabled except when explicitly driven, and test
topics and rows are isolated from the running Compose stack.

## Stage 7A — outgoing lifecycle events and enrollment eligibility

- Every successfully graded attempt (pass or fail) appends an AssessmentGraded
  event to the transactional outbox, keyed by learnerId. Validation failure
  creates neither an attempt nor an event. The relay publishes after commit.
  Submission locks the confirmed enrollment to serialize with completion.
- V6 adds nullable completed_at without changing any merged migration.
  Enrollment.complete is CONFIRMED-only and preserves decided_at.
  EnrollmentLifecycleService.complete locks the enrollment and atomically
  saves the transition and one EnrollmentCompleted outbox event.
  Repeated, missing or non-confirmed enrollments are no-ops. The method is
  an internal application operation, not an externally callable HTTP API.
  Stage 7B must validate and correlate a trusted content completion message
  before calling it. No automatic completion from a passing assessment.
- Proposed M3 HTTP contract (confirm with M3 before integration):
  GET /api/v1/courses/{courseId}/enrollments/me, LEARNER Bearer JWT,
  200 {"enrolled":true} only for CONFIRMED or COMPLETED; false for other
  statuses or no enrollment. The JWT subject, not an arbitrary learnerId
  or forwarded header, determines the learner. Missing authentication is 401,
  wrong role is 403, malformed course UUID is 400.
  The existing gateway route already matches this path.
- Verify MSG-001 payload agreement with notification/reporting and review owners.
  Incoming content/course lifecycle listeners and actual cross-service completion
  are Stage 7B; the existing enrollment rollout flags are unchanged.

Run the focused tests and then the full gate with Java 25 and Docker Desktop:
```powershell
mvn "-Dtest=DomainRulesTest,EnrollmentLifecycleIntegrationTest,EnrollmentApiIntegrationTest,AssessmentCommitIntegrationTest" test
mvn clean verify
```

## Stage 7B — incoming lifecycle integration

### Content completion (Module 3)

The current content-service snapshot publishes flat JSON on
`content.course.completed`, keyed by learnerId:

```json
{"learnerId":"30000000-0000-4000-8000-000000000001",
 "courseId":"89af736b-1d66-4576-bf80-8825a9575431",
 "occurredAt":"2026-12-20T12:00:00Z"}
```

The decoder also accepts Jackson Instant epoch **seconds** with fractional
nanoseconds (not milliseconds). It rejects invalid keys and timestamps.
Because the producer lacks a stable eventId/traceId, the consumer derives a
deterministic UUID from the normalized topic, learner, course and occurrence
time and uses that UUID without hyphens as a fallback trace ID. A later
duplicate with a different timestamp is prevented from emitting another
EnrollmentCompleted by the locked CONFIRMED-only domain transition.
The processed-event claim, enrollment state and outgoing event commit
together. Missing, non-confirmed and older-than-confirmation events are
acknowledged without mutation. Lesson-completed events and a passing quiz
alone are not sufficient to complete a course.

**Do not enable CONTENT_COMPLETION_ENABLED until M3 confirms the wire
format and ensures completion is published only after a committed and
authorized progress update, preferably via a transactional outbox.
The inspected M3 publisher sends before commit and may repeat completion
messages.** The timestamp guard does not prove which enrollment produced a
message; a producer-supplied enrollmentId and stable eventId are preferred
for a future contract revision, especially if re-enrollment/reset is added.

### Course archival (Module 2)

Agreed behavior: archive retires the course for new admissions, rejects
pending validation sagas using COURSE_ARCHIVED (or VALIDATION_TIMEOUT if
their deadline already elapsed), and retains confirmed/completed records.
Existing confirmed enrollments preserve Module 4 access and can complete.
V7 adds a local course gate (id = courseId); requests, archive and validation
replies serialize on the same per-course row, with saga locks acquired
after the course gate. A timed-out saga stays terminal. Following the
archive transaction, new enrollment requests return 409 COURSE_ARCHIVED,
and late replies cannot resurrect rejected enrollments. Until Module 4
receives archive, the normal M2 validation is still required.

Proposed M2 contract: `lms.course.events`, key courseId, standard version-1
envelope, CourseArchived with payload.courseId; CoursePublished on the
shared topic is validated and ignored (archive is terminal).
Module 2 must confirm and implement this producer before rollout. The
archive claim, projection and pending rejection outbox records are atomic.
The per-course lock and all-pending transaction are a deliberate small LMS
tradeoff; very large course cohorts may need batched reconciliation later.

### Rollout checklist

- Both `CONTENT_COMPLETION_ENABLED` and `COURSE_LIFECYCLE_ENABLED` default
  to false. Existing enrollment request/reply flags are unchanged.
- Confirm M3's committed publish and authorization, and M2's archive wire
  contract and validation responder. Coordinate M3's enrollment-check endpoint.
- Provision source and matching-partition DLT topics:
  `content.course.completed`, `content.course.completed.DLT`,
  `lms.course.events`, `lms.course.events.DLT`. Do not recreate or silently
  change existing partitions. The shared Kafka error handler retries transient
  failures three times, then sends to DLT; malformed events go directly to DLT.
- Ensure Compose explicitly passes the flags to M4 before enabling;
  coordinate any shared infra changes with the platform owner.
- No shared infra or other service code is changed by this batch.
- Verify actual cross-service behavior after the owners deliver their changes.
  Broker integration tests simulate M2/M3 producers, not deployed services.

Focused tests, then full gate (Java 25, Docker Desktop):
```powershell
mvn "-Dtest=ContentCompletionDecoderTest,CourseLifecycleDecoderTest,ContentCompletionIntegrationTest,CourseLifecycleIntegrationTest,EnrollmentSagaKafkaIntegrationTest" test
mvn clean verify
```

## Stage 8A — Spring AI draft and review foundation

Spring AI 2.0.2 (2.0.x supports Spring Boot 4.1.x) is added as the
provider-independent ChatClient library. No provider starter, API key, local
model process or external request is required to start the service or run CI.
Tests use a deterministic mocked ChatModel and mocked content-service.

The feature is off by default: `AI_DRAFT_ENABLED=false`. With no configured
ChatModel bean, generation returns 503 AI_UNAVAILABLE even if enabled.
Do not enable in the shared app yet. Stage 8B will configure the agreed real
provider, provider request timeout and circuit breaker, and verify M3's
authorization and courseId/bodyText contract. No fake runtime success response
is installed.

### Endpoints (owner TRAINER, Bearer JWT)

- POST /api/v1/assessments/{id}/questions/ai-draft
  with {"lessonId":"<uuid>","count":1}. Returns a list of stored trainer
  questions, source AI_DRAFT, status DRAFT. This batch supports 1–5
  single-choice questions per request, each with four options and one point.
- POST /api/v1/questions/{id}/approve returns the approved trainer question.
  Editing an AI question resets its approval, and publishing an assessment
  still requires every active question to be approved.

M4 calls content-service directly at
GET /api/v1/internal/lessons/{lessonId}/content, forwarding the trainer JWT.
The response must contain lessonId, courseId, bodyText. A missing courseId
fails closed; a mismatched course returns 403. Input text must be nonblank
and at most 8000 characters. Model output is treated as untrusted, parsed
as strict bounded JSON, and all draft rows are saved together. External
calls happen before the write transaction, with parent state rechecked
during persistence. The model call has a five-concurrent-call bulkhead;
a content HTTP request has a two-second connect/read timeout. Provider
timeout and circuit breaker remain Stage 8B prerequisites.

No migration, shared infrastructure, frontend or other service changes.
Existing manual question creation, assessment grading and enrollment
feature flags are unchanged.

Run these tests with Docker Desktop and Java 25:
```powershell
mvn "-Dtest=AiDraftParserTest,LessonContentClientTest,SpringAiQuestionGeneratorTest,AiDraftIntegrationTest" test
mvn clean verify
```

## Stage 8B — Optional local model and AI dependency resilience

Spring AI's optional Ollama starter uses a configurable model endpoint.
Spring Cloud Circuit Breaker (Resilience4j) uses the same 2025.1.4 BOM as
api-gateway. AI content and model calls have separate breaker IDs, a
20-call count window, 50% failure threshold, 10 s open state and 2 s
time limit by default. A timeout/open circuit returns 503 AI_UNAVAILABLE;
content 403/404 still propagate and do not count as dependency failures.
Malformed model output counts as a model failure; the existing generator
semaphore limits in-flight generation to five, including calls whose caller
has timed out but whose model request has not finished. Cancellation is
best-effort; HTTP client timeouts also bound provider I/O. No model generation
retry is configured. Content GET retries are deferred to the broader
inter-service resilience pass (no retries currently); existing course-service
client and shared gateway are outside this batch.

### Keep normal startup and CI offline

The defaults are AI_DRAFT_ENABLED=false and AI_CHAT_PROVIDER=none.
No Ollama process or paid API key is needed for the normal build or manual
assessment workflow. Tests mock the provider and content; no live model
is used. Model download at startup is disabled.

### Local smoke test (only after M3 contract is ready)

1. Install Ollama (https://ollama.com/download) and pull a local model:
   `ollama pull qwen2.5:3b`. This model is an example, not a required vendor.
   Make sure Ollama is running; `ollama list` should show the model.
2. Start the existing LMS dependencies, then run M4 locally with its normal
   database credentials, Kafka and JWKS settings. Avoid a port conflict
   with an already-running M4 container. In the same PowerShell:
   ```powershell
   $env:AI_DRAFT_ENABLED = "true"
   $env:AI_CHAT_PROVIDER = "ollama"
   $env:OLLAMA_BASE_URL = "http://localhost:11434"
   $env:OLLAMA_MODEL = "qwen2.5:3b"
   # Dev-only override for slower local hardware; formal default is 2s.
   $env:AI_MODEL_TIMEOUT = "60s"
   $env:CONTENT_SERVICE_URL = "http://localhost:8083"
   mvn spring-boot:run
   ```
   Use the actual reachable M3 address. Compose does not automatically pass
   new variables to a container; coordinate environment wiring with the
   platform owner if using Docker. On Docker Desktop an Ollama instance on
   the host can be reached via http://host.docker.internal:11434 if accessible.
   Never expose the model server publicly. No provider API key is stored.
3. As the assessment's owner trainer, create a draft assessment and a lesson
   in the same course with actual nonblank body text (1–8000 chars).
   Module 3 must provide the secured GET
   /api/v1/internal/lessons/{lessonId}/content returning lessonId, courseId,
   bodyText; the trainer JWT must be validated and course ownership enforced.
   M4 deliberately fails closed if the contract is incomplete.
4. POST /api/v1/assessments/{id}/questions/ai-draft with bearer token and
   {"lessonId":"<lesson UUID>","count":1}. Expect 200, source AI_DRAFT and
   status DRAFT. Review the generated answer for correctness, then approve
   via POST /api/v1/questions/{questionId}/approve before publishing.
5. Stop Ollama and repeat on a draft assessment. Expect 503 with
   AI_UNAVAILABLE, no new questions; manual question creation still works.
   Restart the model and allow the circuit to recover. Keep AI disabled in
   the shared app until the real M3 endpoint and provider smoke test pass.

Verify after extracting this patch with Java 25 and Docker Desktop:
```powershell
mvn "-Dtest=LessonContentClientTest,SpringAiQuestionGeneratorTest,AiDraftIntegrationTest" test
mvn clean verify
```


## Cross-service integration verification

See [Cross-Service-Integration.md](docs/Cross-Service-Integration.md) for the live
Compose demo and full-stack regression script. The current Compose snapshot
enables the four M4 enrollment/lifecycle flags; outside Compose they still
default to false. Live AI and M6 notification consumption have separate prerequisites.
