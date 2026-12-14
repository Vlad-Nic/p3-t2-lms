package com.revature.p2.team.lms.enrollment.service;

import com.revature.p2.team.lms.enrollment.enums.EnrollmentStatus;
import com.revature.p2.team.lms.enrollment.model.Enrollment;
import com.revature.p2.team.lms.enrollment.repository.EnrollmentRepository;
import com.revature.p2.team.lms.content.service.ContentService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Synchronizes M4 from M3's authoritative required-lesson completion rule.
 * Internal application service only; call after authenticated, enrollment-checked progress writes.
 */
@Service
public class EnrollmentCompletionService {
    private final AssessmentAccessService access;
    private final EnrollmentService enrollmentService;
    private final EnrollmentRepository repository;
    private final ContentService contentService;

    public EnrollmentCompletionService(AssessmentAccessService access, EnrollmentService enrollmentService,
            EnrollmentRepository repository, ContentService contentService) {
        this.access = access;
        this.enrollmentService = enrollmentService;
        this.repository = repository;
        this.contentService = contentService;
    }

    @Transactional
    public EnrollmentStatus synchronizeCompletion(Long learnerId, Long courseId) {
        access.requireActiveLearner(learnerId);
        Enrollment enrollment = enrollmentService.requireActiveEnrollment(learnerId, courseId);
        EnrollmentStatus expected = contentService.isCourseComplete(learnerId, courseId)
                ? EnrollmentStatus.COMPLETED : EnrollmentStatus.ACTIVE;
        if (enrollment.getStatus() != expected) {
            enrollment.setStatus(expected);
            repository.save(enrollment);
        }
        return expected;
    }
}
