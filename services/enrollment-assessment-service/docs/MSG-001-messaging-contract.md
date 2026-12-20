# MSG-001 — Enrollment and assessment messaging contracts

Status: reviewed and agreed with the coordinating teammate; confirmation with
remaining producer/consumer service owners is required before runtime integration.
Based on the HLD/LLD and ADR 0001. The HLD/LLD uses British spelling (enrolment);
these contracts use American spelling (enrollment) to match the service.

| Topic | Event types | Partition key | Producer | Consumer |
| --- | --- | --- | --- | --- |
| `lms.saga.enrollment.commands` | ValidateCourse | enrollmentId | Enrollment/Assessment | Course |
| `lms.saga.enrollment.replies` | CourseValidated, CourseRejected | enrollmentId | Course | Enrollment/Assessment |
| `lms.enrollment.events` | EnrollmentRequested, EnrollmentConfirmed, EnrollmentRejected, EnrollmentCompleted | learnerId | Enrollment/Assessment | Notification/Reporting, Review |
| `lms.assessment.events` | AssessmentGraded | learnerId | Enrollment/Assessment | Notification/Reporting |

The HLD/LLD specifies 3 partitions in dev/stage, replication factor 1 in dev and
3 in a real cluster, .DLT dead-letter topics, and three consumer retries before
dead-letter handling. The course-reply listener uses three retries after the
initial delivery for transient failures, including database deadlocks. Invalid
wire messages go directly to the DLT; the source offset advances after successful
processing or acknowledged recovery. Provision the source and matching DLT
partitions before enabling the listener.

## Standard envelope (schema version 1)

```json
{
  "eventId": "6cf57f6b-a80f-48da-b502-e226efbd2971",
  "eventType": "AssessmentGraded",
  "schemaVersion": 1,
  "occurredAt": "2026-12-18T15:00:00Z",
  "traceId": "4bf92f3577b34da6a3ce929d0e0e4736",
  "payload": {
    "attemptId": "b146d211-91cd-4702-8cc2-27a7a4307bb0",
    "assessmentId": "246aed79-96df-40f7-a19a-43258b300318",
    "enrollmentId": "bd702cb3-4628-41ec-b981-5fa63723264d",
    "learnerId": "c73af734-bfe0-4dda-a378-e5975dc5bdd2",
    "courseId": "a9337ae0-2521-49e8-b5b7-5f5484c41742",
    "score": 8,
    "maxScore": 10,
    "passed": true
  }
}
```

| Event | Payload fields |
| --- | --- |
| ValidateCourse | sagaId, enrollmentId, courseId, learnerId |
| CourseValidated | sagaId, enrollmentId, courseId |
| CourseRejected | sagaId, enrollmentId, courseId, reason |
| EnrollmentRequested | enrollmentId, learnerId, courseId |
| EnrollmentConfirmed | enrollmentId, learnerId, courseId |
| EnrollmentRejected | enrollmentId, learnerId, courseId, reason |
| EnrollmentCompleted | enrollmentId, learnerId, courseId, completedAt |
| AssessmentGraded | attemptId, assessmentId, enrollmentId, learnerId, courseId, score, maxScore, passed |

IDs are UUID strings. Times use UTC ISO 8601. EnrollmentCompleted will support
review eligibility; confirm the exact payload with the Review Service owner.

## Persistence conventions

See V2__messaging_tables.sql for the column definitions and V3__outbox_failed_status.sql for the terminal FAILED status.

- outbox.id matches the envelope eventId. The payload column stores the complete
  serialized envelope, not just its nested payload object.
- The business change and outbox insert must share a local database transaction.
- The publisher must wait for broker acknowledgment before marking SENT; retries
  may deliver a duplicate. The relay locks each event row and rechecks its
  status and due time before sending. Delayed retries may reorder events.
- Optional null payload fields are omitted; producers must supply all required
  contract fields, including the non-null UUID partition key.
- An outbox event becomes FAILED after OUTBOX_MAX_ATTEMPTS failed publication
  attempts (default 4, including the initial attempt). FAILED and SENT are terminal
  for the automatic publisher; FAILED rows are retained for investigation.
- processed_events is unique on (consumer_name, event_id). The record and its
  corresponding business operation must share a database transaction.
- Consumer offset acknowledgment follows successful processing/commit.
- A deadlock during event claiming must retry the entire consumer transaction
  after rollback, never retry just the claim inside the failed transaction.
- UUID columns use CHAR(36) and audit timestamps use UTC DATETIME(6).
- Confirm compatibility with the remaining producer/consumer service owners
  before runtime integration. The relay and course-reply listener infrastructure
  are implemented. Stage 6B implements the real saga handler, saga state, and request/decision
  events. The listener and HTTP enrollment creation remain disabled by default
  until rollout prerequisites are ready. Stage 6C adds a persisted validation
  deadline (30 seconds by default). Expiry atomically records enrollment
  REJECTED, saga FAILED and an EnrollmentRejected outbox event with reason
  VALIDATION_TIMEOUT. Late replies are ignored after the terminal decision;
  the reply handler applies the deadline even if the worker has not polled.
  The original request trace ID is retained for timeout outcomes. Actual
  course-service command/reply integration and other listeners remain pending.

## Stage 7A producer implementation

AssessmentGraded is queued inside the attempt transaction, once per accepted
submission regardless of pass/fail. Aggregate type AssessmentAttempt, aggregate
ID attemptId; partition key learnerId. EnrollmentCompleted is queued inside
the locked CONFIRMED-to-COMPLETED transaction. Aggregate type Enrollment,
aggregate ID enrollmentId; partition key learnerId; completedAt is the UTC
microsecond completion time persisted with the enrollment. Repeated completion
calls cannot enqueue a second event for that enrollment. Relay delivery remains
at-least-once, so consumers still deduplicate by eventId.

Stage 7B will connect validated incoming completion signals and course archival
events. This batch does not expose a completion mutation endpoint or complete
enrollments solely because an assessment passed. Confirm the payload with
Module 5 and Module 6 before enabling their consumers.

## Stage 7B incoming contracts and rollout (producer confirmation required)

| Topic | Key | Message | Consumer |
| --- | --- | --- | --- |
| content.course.completed | learnerId | Current flat CourseCompletedEvent: learnerId, courseId, occurredAt (ISO instant or epoch seconds with fractional nanos) | Enrollment |
| lms.course.events | courseId | Proposed MSG-001 v1 CourseArchived / CoursePublished with payload.courseId | Enrollment |

M3's flat event does not have an eventId or traceId. The consumer derives a
namespaced stable UUID from learnerId, courseId and normalized occurredAt
and a fallback traceId. Confirm transactional/post-commit event publication
with M3 before enabling. A follow-up versioned envelope and enrollmentId
would provide stronger correlation; do not switch message format without
coordination. Both listeners reuse existing processed_events, transaction
boundaries, retries and source-topic .DLT routing.

Proposed M2 archive example:
```json
{
  "eventId":"c35e0d95-b5c5-4e2d-9941-328b34f4c84d",
  "eventType":"CourseArchived",
  "schemaVersion":1,
  "occurredAt":"2026-12-20T12:00:00Z",
  "traceId":"4bf92f3577b34da6a3ce929d0e0e4736",
  "payload":{"courseId":"89af736b-1d66-4576-bf80-8825a9575431"}
}
```
Archive is terminal; preserve confirmed and completed enrollments, reject
pending and new requests. Already-expired pending sagas retain timeout semantics.
CoursePublished is not an unarchive event. Both listeners remain disabled
until producers and matching-partition topics/DLTs are ready.
