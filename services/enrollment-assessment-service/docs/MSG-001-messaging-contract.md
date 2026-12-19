# MSG-001 — Enrollment and assessment messaging contracts (proposal)

Status: proposed, pending team confirmation. Based on the HLD/LLD and ADR 0001.
The HLD/LLD uses British spelling (enrolment); the proposed contracts below use
American spelling (enrollment) to match the service. Confirm before integration.

| Topic | Event types | Partition key | Producer | Consumer |
| --- | --- | --- | --- | --- |
| `lms.saga.enrollment.commands` | ValidateCourse | enrollmentId | Enrollment/Assessment | Course |
| `lms.saga.enrollment.replies` | CourseValidated, CourseRejected | enrollmentId | Course | Enrollment/Assessment |
| `lms.enrollment.events` | EnrollmentRequested, EnrollmentConfirmed, EnrollmentRejected, EnrollmentCompleted | learnerId | Enrollment/Assessment | Notification/Reporting, Review |
| `lms.assessment.events` | AssessmentGraded | learnerId | Enrollment/Assessment | Notification/Reporting |

The HLD/LLD specifies 3 partitions in dev/stage, replication factor 1 in dev and
3 in a real cluster, .DLT dead-letter topics, and three consumer retries before
dead-letter handling. Topic provisioning and runtime retry handling are not
implemented in this batch.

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

| Event | Proposed payload fields |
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

See V2__messaging_tables.sql for exact proposed column definitions.

- outbox.id matches the envelope eventId. The payload column stores the complete
  serialized envelope, not just its nested payload object.
- The business change and outbox insert must share a local database transaction.
- The publisher must wait for broker acknowledgment before marking SENT; retries
  may deliver a duplicate. Concurrent publishers require coordination.
- processed_events is unique on (consumer_name, event_id). The record and its
  corresponding business operation must share a database transaction.
- Consumer offset acknowledgment follows successful processing/commit.
- UUID columns use CHAR(36) and audit timestamps use UTC DATETIME(6).
- The schema and naming are proposed, pending team agreement. Runtime publishers,
  listeners, saga state and actual lifecycle event generation come later.
