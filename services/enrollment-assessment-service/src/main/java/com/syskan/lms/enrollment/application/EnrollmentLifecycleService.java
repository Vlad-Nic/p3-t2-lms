package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.domain.Enrollment;
import com.syskan.lms.enrollment.domain.EnrollmentStatus;
import com.syskan.lms.enrollment.infrastructure.EnrollmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class EnrollmentLifecycleService {
    private static final Set<EnrollmentStatus> ACCESS_STATUSES =
            Set.of(EnrollmentStatus.CONFIRMED, EnrollmentStatus.COMPLETED);
    private final EnrollmentRepository enrollments;
    private final OutboxWriter outbox;

    public EnrollmentLifecycleService(EnrollmentRepository enrollments, OutboxWriter outbox) {
        this.enrollments = enrollments;
        this.outbox = outbox;
    }

    @Transactional(readOnly = true)
    public boolean isLearnerEnrolled(UUID learnerId, UUID courseId) {
        return enrollments.existsByLearnerIdAndCourseIdAndStatusIn(learnerId, courseId, ACCESS_STATUSES);
    }

    /**
     * Internal application operation for a trusted completion signal (Stage 7B).
     * No public completion endpoint. The caller must validate the incoming event
     * and identify the correct enrollment. Duplicate or ineligible signals are no-ops.
     */
    @Transactional
    public boolean complete(UUID enrollmentId, Instant completedAt, String traceId) {
        Enrollment enrollment = enrollments.findByIdForUpdate(enrollmentId).orElse(null);
        if (enrollment == null || enrollment.getStatus() != EnrollmentStatus.CONFIRMED) {
            return false;
        }
        enrollment.complete(completedAt);
        outbox.append(enrollment.getLearnerId(), "Enrollment", enrollment.getId(),
                MessagingEventType.ENROLLMENT_COMPLETED, traceId,
                Map.of("enrollmentId", enrollment.getId(), "learnerId", enrollment.getLearnerId(),
                        "courseId", enrollment.getCourseId(),
                        "completedAt", enrollment.getCompletedAt().toString()));
        return true;
    }
}
