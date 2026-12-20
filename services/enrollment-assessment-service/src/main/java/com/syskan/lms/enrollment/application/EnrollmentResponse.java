package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.domain.Enrollment;
import com.syskan.lms.enrollment.domain.EnrollmentStatus;

import java.time.Instant;
import java.util.UUID;

public record EnrollmentResponse(UUID enrollmentId, UUID learnerId, UUID courseId,
                                 EnrollmentStatus status, String rejectionReason,
                                 Instant requestedAt, Instant decidedAt) {
    public static EnrollmentResponse from(Enrollment enrollment) {
        return new EnrollmentResponse(enrollment.getId(), enrollment.getLearnerId(), enrollment.getCourseId(),
                enrollment.getStatus(), enrollment.getRejectionReason(), enrollment.getRequestedAt(),
                enrollment.getDecidedAt());
    }
}
