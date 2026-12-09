package com.revature.p2.team.lms.review.integration;

import java.util.Optional;

import org.springframework.stereotype.Component;

import com.revature.p2.team.lms.common.exceptions.NotFoundException;
import com.revature.p2.team.lms.common.security.CurrentUser;
import com.revature.p2.team.lms.enrollment.enums.EnrollmentStatus;
import com.revature.p2.team.lms.enrollment.model.Enrollment;
import com.revature.p2.team.lms.enrollment.service.EnrollmentService;

@Component
public class EnrollmentServiceLookup implements EnrollmentLookup {

    private final EnrollmentService enrollmentService;
    private final CurrentUser currentUser;

    public EnrollmentServiceLookup(EnrollmentService enrollmentService, CurrentUser currentUser) {
        this.enrollmentService = enrollmentService;
        this.currentUser = currentUser;
    }

    @Override
    public Optional<EnrollmentSnapshot> findById(Long enrollmentId) {
        Enrollment enrollment;
        try {
            enrollment = enrollmentService.getEnrollment(enrollmentId, currentUser.id());
        } catch (NotFoundException e) {
            return Optional.empty();
        }
        if (!enrollment.isActive()) {
            return Optional.empty();
        }
        return Optional.of(new EnrollmentSnapshot(
                enrollment.getId(),
                enrollment.getCourseId(),
                enrollment.getLearnerId(),
                enrollment.getStatus() == EnrollmentStatus.COMPLETED));
    }
}
