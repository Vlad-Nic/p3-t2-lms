package com.revature.p2.team.lms.enrollment.service;

import com.revature.p2.team.lms.common.security.RoleName;
import com.revature.p2.team.lms.course.service.CourseAccessService;
import com.revature.p2.team.lms.identity.service.IdentityService;
import com.revature.p2.team.lms.common.exceptions.NotFoundException;
import com.revature.p2.team.lms.enrollment.event.EnrollmentConfirmed;
import com.revature.p2.team.lms.enrollment.model.Enrollment;
import com.revature.p2.team.lms.enrollment.repository.EnrollmentRepository;
import com.revature.p2.team.lms.enrollment.exception.DuplicateEnrollmentException;
import com.revature.p2.team.lms.enrollment.enums.EnrollmentStatus;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;

@Service
public class EnrollmentService {

        private final EnrollmentRepository enrollmentRepository;
        private final ApplicationEventPublisher eventPublisher;
        private final IdentityService identityService;
        private final CourseAccessService courseAccessService;

        public EnrollmentService(
                        EnrollmentRepository enrollmentRepository,
                        ApplicationEventPublisher eventPublisher,
                        IdentityService identityService,
                        CourseAccessService courseAccessService) {

                this.enrollmentRepository = enrollmentRepository;
                this.eventPublisher = eventPublisher;
                this.identityService = identityService;
                this.courseAccessService = courseAccessService;
        }

        @Transactional
        public Enrollment enroll(Long learnerId, Long courseId) {

                requireActiveLearner(learnerId);
                courseAccessService.requirePublishedCourse(courseId);

                // Include inactive rows so re-enrollment can reuse the unique learner/course record.
                Optional<Enrollment> existingEnrollment = enrollmentRepository.findByLearnerIdAndCourseId(learnerId,
                                courseId);

                if (existingEnrollment.isPresent()) {

                        Enrollment enrollment = existingEnrollment.get();

                        if (enrollment.isActive()) {

                                throw new DuplicateEnrollmentException("Learner is already enrolled in this course.");
                        }

                        // Reactivation keeps the original enrollment ID and enrollment date.
                        enrollment.reactivate();

                        return saveAndPublishConfirmation(enrollment);
                }

                Enrollment enrollment = new Enrollment(learnerId, courseId);

                return saveAndPublishConfirmation(enrollment);
        }

        private Enrollment saveAndPublishConfirmation(Enrollment enrollment) {
                Enrollment saved = enrollmentRepository.save(enrollment);
                eventPublisher.publishEvent(new EnrollmentConfirmed(enrollment.getLearnerId()));
                return saved;
        }

        // Notification consumers receive IDs only, never enrollment entities or foreign repositories.
        @Transactional(readOnly = true)
        public List<Long> getEnrolledLearnerIds(Long courseId) {
                return enrollmentRepository.findByCourseIdAndActiveTrue(courseId).stream()
                                .filter(e -> e.getStatus() != EnrollmentStatus.CANCELLED)
                                .map(Enrollment::getLearnerId)
                                .distinct()
                                .toList();
        }

        @Transactional(readOnly = true)
        public long countActiveEnrollments() {
                return enrollmentRepository.countByActiveTrue();
        }

        @Transactional(readOnly = true)
        public long countActiveCompletions() {
                return enrollmentRepository.countByActiveTrueAndStatus(EnrollmentStatus.COMPLETED);
        }

        @Transactional(readOnly = true)
        public List<Enrollment> getLearnerEnrollments(Long learnerId) {

                return enrollmentRepository
                                .findByLearnerIdAndActiveTrue(learnerId);
        }

        @Transactional(readOnly = true)
        public boolean isLearnerEnrolled(Long learnerId, Long courseId) {

                return enrollmentRepository
                                .findByLearnerIdAndCourseIdAndActiveTrue(learnerId, courseId)
                                .filter(enrollment -> enrollment.getStatus() != EnrollmentStatus.CANCELLED)
                                .isPresent();
        }

        @Transactional(readOnly = true)
        public Enrollment getEnrollment(
                        Long enrollmentId, Long learnerId) {

                Enrollment enrollment = enrollmentRepository
                                .findById(enrollmentId)
                                .orElseThrow(() -> new NotFoundException("Enrollment not found"));

                if (!enrollment.getLearnerId().equals(learnerId)) {
                        throw new AccessDeniedException("You do not own this enrollment.");
                }

                return enrollment;
        }

        @Transactional(readOnly = true)
        public Enrollment requireActiveEnrollment(
                        Long learnerId,
                        Long courseId) {

                Enrollment enrollment = enrollmentRepository
                                .findByLearnerIdAndCourseIdAndActiveTrue(learnerId, courseId)
                                .orElseThrow(() -> new AccessDeniedException("An active course enrollment is required."));

                if (enrollment.getStatus() == EnrollmentStatus.CANCELLED) {

                        throw new AccessDeniedException("An active course enrollment is required.");
                }

                return enrollment;
        }

        @Transactional
        public void softDeleteEnrollment(
                        Long enrollmentId, Long learnerId) {

                Enrollment enrollment = getEnrollment(enrollmentId, learnerId);

                // Keep the row available to assessment attempts while removing it from active enrollments.
                enrollment.cancel();

                enrollmentRepository.save(enrollment);
        }

        private void requireActiveLearner(Long learnerId) {

                if (learnerId == null) {

                        throw new AccessDeniedException("Authenticated learner is required.");
                }

                if (!identityService.isActiveUserWithRole(learnerId, RoleName.LEARNER)) {

                        throw new AccessDeniedException("An active learner account is required.");
                }
        }
}
