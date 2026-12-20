package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.common.ApiException;
import com.syskan.lms.enrollment.domain.*;
import com.syskan.lms.enrollment.infrastructure.*;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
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

    private final EnrollmentRepository enrollments;
    private final EnrollmentSagaRepository sagas;
    private final OutboxWriter outbox;

    public EnrollmentSagaService(EnrollmentRepository enrollments, EnrollmentSagaRepository sagas,
                                 OutboxWriter outbox) {
        this.enrollments = enrollments;
        this.sagas = sagas;
        this.outbox = outbox;
    }

    /** Enrollment, saga and both events are committed together, before the response is returned. */
    @Transactional
    public EnrollmentResponse request(UUID learnerId, UUID courseId, String traceId) {
        if (enrollments.existsByLearnerIdAndCourseIdAndStatusIn(learnerId, courseId, LIVE)) {
            throw duplicate();
        }

        Enrollment enrollment = new Enrollment(learnerId, courseId, Instant.now());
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

        EnrollmentSaga saga = sagas.save(new EnrollmentSaga(learnerId, enrollment.getId()));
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

        Instant now = Instant.now();
        switch (reply.eventType()) {
            case COURSE_VALIDATED -> {
                enrollment.confirm(now);
                saga.complete();
                outbox.append(enrollment.getLearnerId(), AGGREGATE, enrollment.getId(),
                        MessagingEventType.ENROLLMENT_CONFIRMED, reply.traceId(), payload(enrollment));
            }
            case COURSE_REJECTED -> {
                String reason = reply.reason();
                if (reason == null || reason.isBlank() || reason.length() > 255) {
                    throw new InvalidMessagingEventException("Invalid course rejection reason");
                }
                enrollment.reject(reason, now);
                saga.compensate();
                outbox.append(enrollment.getLearnerId(), AGGREGATE, enrollment.getId(),
                        MessagingEventType.ENROLLMENT_REJECTED, reply.traceId(),
                        Map.of("enrollmentId", enrollment.getId(), "courseId", enrollment.getCourseId(),
                                "learnerId", enrollment.getLearnerId(), "reason", reason));
            }
            default -> throw new InvalidMessagingEventException("Unsupported course reply type");
        }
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
