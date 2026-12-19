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

The listener infrastructure handles MSG-001 CourseValidated and CourseRejected
replies on `lms.saga.enrollment.replies`. It is intentionally disabled by
default: set `COURSE_REPLIES_ENABLED=true` only after the saga implements
CourseReplyHandler and the source and `.DLT` topics have been provisioned
with matching partitions. Startup rejects enabling the listener without a
handler. There is no placeholder business operation.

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

The real saga handler and other incoming event listeners follow in subsequent
batches. The end-to-end KafkaMessagingIntegrationTest explicitly starts the
listener with a test-only handler and provisions isolated source, publication,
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
  Saga state and workflow messaging integration follow in later migrations and batches.
- Never edit a merged migration; add a new numbered migration instead.

The original backend/ and frontend/ are untouched.
