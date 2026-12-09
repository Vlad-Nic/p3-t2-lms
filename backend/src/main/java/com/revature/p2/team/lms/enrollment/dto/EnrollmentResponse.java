package com.revature.p2.team.lms.enrollment.dto;

import com.revature.p2.team.lms.enrollment.enums.EnrollmentStatus;
import com.revature.p2.team.lms.enrollment.model.Enrollment;

import java.time.LocalDateTime;

public record EnrollmentResponse(
        Long id,
        Long learnerId,
        Long courseId,
        EnrollmentStatus status,
        LocalDateTime enrolledAt
) {

    public static EnrollmentResponse from(
            Enrollment enrollment) {

        return new EnrollmentResponse(
                enrollment.getId(),
                enrollment.getLearnerId(),
                enrollment.getCourseId(),
                enrollment.getStatus(),
                enrollment.getEnrolledAt()
        );
    }
}