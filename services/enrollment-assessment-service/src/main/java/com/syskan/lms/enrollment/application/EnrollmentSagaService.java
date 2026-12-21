package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.common.ApiException;
import com.syskan.lms.enrollment.domain.*;
import com.syskan.lms.enrollment.infrastructure.*;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class EnrollmentSagaService implements CourseReplyHandler {
    private static final Set<EnrollmentStatus> LIVE = Set.of(
            EnrollmentStatus.PENDING, EnrollmentStatus.CONFIRMED, EnrollmentStatus.COMPLETED);
    private static final String LIVE_CONSTRAINT = "uk_enrollments_live";
    private static final String AGGREGATE = "Enrollment";
    public static final String VALIDATION_TIMEOUT = "VALIDATION_TIMEOUT";

    private final EnrollmentRepository enrollments;
    private final EnrollmentSagaRepository sagas;
    private final OutboxWriter outbox;
    private final long validationTimeoutMs;
    private final CourseEnrollmentGate courseGate;

    public EnrollmentSagaService(EnrollmentRepository enrollments, EnrollmentSagaRepository sagas,
                                 OutboxWriter outbox, CourseEnrollmentGate courseGate,
                                 @Value("${lms.saga.validation-timeout-ms}") long validationTimeoutMs) {
        if (validationTimeoutMs < 1) {
            throw new IllegalArgumentException("Saga validation timeout must be positive");
        }
        this.validationTimeoutMs = validationTimeoutMs;
        this.enrollments = enrollments;
        this.sagas = sagas;
        this.outbox = outbox;
        this.courseGate = courseGate;
    }

    /** Enrollment, saga and both events are committed together, before the response is returned. */
    @Transactional
    public EnrollmentResponse request(UUID learnerId, UUID courseId, String traceId) {
        if (courseGate.lockAndIsArchived(courseId)) {
            throw new ApiException(HttpStatus.CONFLICT, "COURSE_ARCHIVED",
                    "Archived courses do not accept new enrollments");
        }
        if (enrollments.existsByLearnerIdAndCourseIdAndStatusIn(learnerId, courseId, LIVE)) {
            throw duplicate();
        }

        Instant requestedAt = Instant.now();
        Enrollment enrollment = new Enrollment(learnerId, courseId, requestedAt);
        try {
            // Flush the unique constraint before constructing any events. The pre-check alone
            // cannot prevent two concurrent requests. A losing transaction must roll back.
            enrollments.saveAndFlush(enrollment);
        } catch (DataIntegrityViolationException ex) {
            if (isLiveSlotViolation(ex)) {
                throw duplicate();
            }
            throw ex;
        }

        EnrollmentSaga saga = sagas.save(new EnrollmentSaga(learnerId, enrollment.getId(),
                requestedAt.plusMillis(validationTimeoutMs), traceId));
        outbox.append(learnerId, AGGREGATE, enrollment.getId(), MessagingEventType.ENROLLMENT_REQUESTED,
                traceId, payload(enrollment));
        outbox.append(learnerId, AGGREGATE, enrollment.getId(), MessagingEventType.VALIDATE_COURSE,
                traceId, Map.of("sagaId", saga.getId(), "enrollmentId", enrollment.getId(),
                        "courseId", courseId, "learnerId", learnerId));
        return EnrollmentResponse.from(enrollment);
    }

    static boolean isLiveSlotViolation(DataIntegrityViolationException ex) {
        if (!(ex.getCause() instanceof ConstraintViolationException constraint)) {
            return false;
        }
        String name = constraint.getConstraintName();
        return name != null && (name.equals(LIVE_CONSTRAINT) || name.endsWith("." + LIVE_CONSTRAINT));
    }

    @Transactional(readOnly = true)
    public EnrollmentResponse get(UUID id, UUID caller, boolean admin) {
        Enrollment enrollment = enrollments.findById(id).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "ENROLLMENT_NOT_FOUND", "Enrollment not found"));
        if (!admin && !enrollment.getLearnerId().equals(caller)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ENROLLMENT_FORBIDDEN", "Enrollment access denied");
        }
        return EnrollmentResponse.from(enrollment);
    }

    @Transactional(readOnly = true)
    public List<EnrollmentResponse> history(UUID learnerId) {
        return enrollments.findByLearnerIdOrderByRequestedAtDesc(learnerId).stream()
                .map(EnrollmentResponse::from).toList();
    }

    /** Called in the same transaction as the processed-event claim. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void handle(CourseValidationReply reply) {
        // Same lock order as archive: course gate, saga, enrollment.
        courseGate.lockAndIsArchived(reply.courseId());
        EnrollmentSaga saga = sagas.findByIdForUpdate(reply.sagaId()).orElseThrow(() ->
                new InvalidMessagingEventException("Unknown enrollment saga"));
        if (!saga.getEnrollmentId().equals(reply.enrollmentId())) {
            throw new InvalidMessagingEventException("Reply enrollment does not match saga");
        }
        // A missing enrollment would violate the local FK; retry rather than acknowledge it.
        Enrollment enrollment = enrollments.findById(saga.getEnrollmentId()).orElseThrow();
        if (!enrollment.getCourseId().equals(reply.courseId())) {
            throw new InvalidMessagingEventException("Reply course does not match enrollment");
        }
        if (saga.getStatus() != SagaStatus.VALIDATING) {
            // A different eventId can represent the same step. First committed decision wins.
            return;
        }

        // Validate the active step's reply before acting on it. A malformed reply should go to
        // the DLT; the independent timeout worker will still expire a missing valid reply.
        boolean validated = switch (reply.eventType()) {
            case COURSE_VALIDATED -> true;
            case COURSE_REJECTED -> {
                String reason = reply.reason();
                if (reason == null || reason.isBlank() || reason.length() > 255) {
                    throw new InvalidMessagingEventException("Invalid course rejection reason");
                }
                yield false;
            }
            default -> throw new InvalidMessagingEventException("Unsupported course reply type");
        };

        Instant now = Instant.now();
        // The wall-clock decision is made after acquiring the same row lock as the timeout worker.
        // A reply received at/after the deadline cannot confirm or compensate with another reason.
        if (saga.deadlineReached(now)) {
            timeout(saga, enrollment, now);
        } else if (validated) {
            enrollment.confirm(now);
            saga.complete();
            outbox.append(enrollment.getLearnerId(), AGGREGATE, enrollment.getId(),
                    MessagingEventType.ENROLLMENT_CONFIRMED, reply.traceId(), payload(enrollment));
        } else {
            enrollment.reject(reply.reason(), now);
            saga.compensate();
            publishRejection(enrollment, reply.traceId(), reply.reason());
        }
    }

    /**
     * Retirement is not deletion: preserve confirmed/completed enrollments.
     * Reject all pending sagas and prevent future requests for this course.
     * The event claim, course gate and outcome outbox rows share a transaction.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void archive(UUID courseId, Instant occurredAt, String traceId) {
        if (courseGate.lockAndIsArchived(courseId)) return;
        courseGate.markArchived(courseId, occurredAt);
        for (UUID sagaId : courseGate.pendingSagaIds(courseId)) {
            EnrollmentSaga saga = sagas.findByIdForUpdate(sagaId).orElseThrow();
            // Expiry may have won the saga lock since the candidate scan.
            if (saga.getStatus() == SagaStatus.VALIDATING) {
                Enrollment enrollment = enrollments.findByIdForUpdate(saga.getEnrollmentId()).orElseThrow();
                Instant now = Instant.now();
                if (saga.deadlineReached(now)) {
                    timeout(saga, enrollment, now);
                } else {
                    rejectArchived(saga, enrollment, now, traceId);
                }
            }
        }
    }

    private void rejectArchived(EnrollmentSaga saga, Enrollment enrollment, Instant now, String traceId) {
        enrollment.reject("COURSE_ARCHIVED", now);
        saga.compensate();
        publishRejection(enrollment, traceId, "COURSE_ARCHIVED");
    }

    /** Each scheduled candidate has an independent transaction. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void expire(UUID sagaId) {
        EnrollmentSaga saga = sagas.findByIdForUpdate(sagaId).orElse(null);
        if (saga == null || saga.getStatus() != SagaStatus.VALIDATING) {
            return;
        }
        Instant now = Instant.now();
        if (!saga.deadlineReached(now)) {
            return;
        }
        Enrollment enrollment = enrollments.findById(saga.getEnrollmentId()).orElseThrow();
        timeout(saga, enrollment, now);
    }

    private void timeout(EnrollmentSaga saga, Enrollment enrollment, Instant now) {
        enrollment.reject(VALIDATION_TIMEOUT, now);
        saga.fail();
        publishRejection(enrollment, saga.getTraceId(), VALIDATION_TIMEOUT);
    }

    private void publishRejection(Enrollment enrollment, String traceId, String reason) {
        outbox.append(enrollment.getLearnerId(), AGGREGATE, enrollment.getId(),
                MessagingEventType.ENROLLMENT_REJECTED, traceId,
                Map.of("enrollmentId", enrollment.getId(), "courseId", enrollment.getCourseId(),
                        "learnerId", enrollment.getLearnerId(), "reason", reason));
    }

    private static Map<String, UUID> payload(Enrollment enrollment) {
        return Map.of("enrollmentId", enrollment.getId(), "courseId", enrollment.getCourseId(),
                "learnerId", enrollment.getLearnerId());
    }

    private static ApiException duplicate() {
        return new ApiException(HttpStatus.CONFLICT, "DUPLICATE_ENROLLMENT",
                "A live enrollment already exists for this learner and course");
    }
}
