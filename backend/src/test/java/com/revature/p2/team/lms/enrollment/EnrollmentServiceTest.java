package com.revature.p2.team.lms.enrollment;

import com.revature.p2.team.lms.common.exceptions.NotFoundException;
import com.revature.p2.team.lms.common.security.RoleName;
import com.revature.p2.team.lms.identity.service.IdentityService;
import com.revature.p2.team.lms.enrollment.model.Enrollment;
import com.revature.p2.team.lms.enrollment.repository.EnrollmentRepository;
import com.revature.p2.team.lms.enrollment.service.EnrollmentService;
import com.revature.p2.team.lms.enrollment.exception.DuplicateEnrollmentException;
import com.revature.p2.team.lms.enrollment.enums.EnrollmentStatus;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class EnrollmentServiceTest {

        @Mock
        private EnrollmentRepository enrollmentRepository;

        @org.mockito.Mock
        private org.springframework.context.ApplicationEventPublisher eventPublisher;

        @Mock
        private IdentityService identityService;

        @Mock
        private com.revature.p2.team.lms.course.service.CourseAccessService courseAccessService;

        @InjectMocks
        private EnrollmentService enrollmentService;

        private Long learnerId;
        private Long courseId;

        @BeforeEach
        void setUp() {
                learnerId = 10L;
                courseId = 100L;
        }

        @Test
        void enroll_shouldSaveEnrollment_whenNotAlreadyEnrolled() {

                when(identityService.isActiveUserWithRole(
                                learnerId, RoleName.LEARNER))
                                .thenReturn(true);

                when(enrollmentRepository
                                .findByLearnerIdAndCourseId(learnerId, courseId))
                                .thenReturn(Optional.empty());

                when(enrollmentRepository.save(any(Enrollment.class)))
                                .thenAnswer(invocation -> invocation.getArgument(0));

                Enrollment result = enrollmentService.enroll(learnerId, courseId);

                assertNotNull(result);
                assertEquals(learnerId, result.getLearnerId());
                assertEquals(courseId, result.getCourseId());
                assertTrue(result.isActive());
                assertEquals(EnrollmentStatus.ACTIVE, result.getStatus());
                verify(courseAccessService).requirePublishedCourse(courseId);

                verify(enrollmentRepository, times(1))
                                .save(any(Enrollment.class));
        }

        @Test
        void enroll_shouldThrowException_whenAlreadyEnrolled() {

                when(identityService.isActiveUserWithRole(
                                learnerId, RoleName.LEARNER))
                                .thenReturn(true);

                Enrollment existingEnrollment = new Enrollment(learnerId, courseId);

                when(enrollmentRepository
                                .findByLearnerIdAndCourseId(learnerId, courseId))
                                .thenReturn(Optional.of(existingEnrollment));

                DuplicateEnrollmentException exception = assertThrows(
                                DuplicateEnrollmentException.class,
                                () -> enrollmentService.enroll(learnerId, courseId));

                assertEquals("Learner is already enrolled in this course.", exception.getMessage());
                assertEquals("ALREADY_ENROLLED", exception.getCode());
                assertEquals(HttpStatus.CONFLICT, exception.getStatus());

                verify(enrollmentRepository, never())
                                .save(any(Enrollment.class));

        }

        @Test
        void enroll_shouldReactivateEnrollment_whenPreviouslyCancelled() {

                when(identityService.isActiveUserWithRole(
                                learnerId, RoleName.LEARNER))
                                .thenReturn(true);

                Enrollment existingEnrollment = new Enrollment(learnerId, courseId);

                existingEnrollment.setActive(false);
                existingEnrollment.setStatus(EnrollmentStatus.CANCELLED);

                var originalEnrolledAt = existingEnrollment.getEnrolledAt();

                when(enrollmentRepository
                                .findByLearnerIdAndCourseId(learnerId, courseId))
                                .thenReturn(Optional.of(existingEnrollment));

                when(enrollmentRepository.save(existingEnrollment))
                                .thenReturn(existingEnrollment);

                Enrollment result = enrollmentService.enroll(learnerId, courseId);

                assertNotNull(result);
                assertSame(existingEnrollment, result);
                assertTrue(result.isActive());
                assertEquals(EnrollmentStatus.ACTIVE, result.getStatus());
                assertEquals(learnerId, result.getLearnerId());
                assertEquals(courseId, result.getCourseId());
                assertEquals(originalEnrolledAt, result.getEnrolledAt());

                verify(enrollmentRepository, times(1))
                                .save(same(existingEnrollment));
        }

        @Test
        void getLearnerEnrollments_shouldReturnActiveEnrollments() {

                Enrollment enrollment = new Enrollment(learnerId, courseId);

                when(enrollmentRepository
                                .findByLearnerIdAndActiveTrue(learnerId))
                                .thenReturn(List.of(enrollment));

                List<Enrollment> result = enrollmentService.getLearnerEnrollments(learnerId);

                assertEquals(1, result.size());
                assertEquals(courseId, result.get(0).getCourseId());
                assertEquals(learnerId, result.get(0).getLearnerId());
        }

        @Test
        void getLearnerEnrollments_shouldReturnEmptyList() {

                when(enrollmentRepository
                                .findByLearnerIdAndActiveTrue(learnerId))
                                .thenReturn(List.of());

                List<Enrollment> result = enrollmentService.getLearnerEnrollments(learnerId);

                assertTrue(result.isEmpty());
        }

        @Test
        void isLearnerEnrolled_shouldReturnTrue_whenEnrolled() {

                Enrollment enrollment = new Enrollment(learnerId, courseId);

                when(enrollmentRepository
                                .findByLearnerIdAndCourseIdAndActiveTrue(learnerId, courseId))
                                .thenReturn(Optional.of(enrollment));

                assertTrue(enrollmentService.isLearnerEnrolled(learnerId, courseId));
        }

        @Test
        void isLearnerEnrolled_shouldReturnFalse_whenNotEnrolled() {

                when(enrollmentRepository
                                .findByLearnerIdAndCourseIdAndActiveTrue(learnerId, courseId))
                                .thenReturn(Optional.empty());

                assertFalse(enrollmentService.isLearnerEnrolled(learnerId, courseId));
        }

        @Test
        void getEnrollment_shouldReturnEnrollment_whenOwned() {

                Enrollment enrollment = new Enrollment(learnerId, courseId);

                when(enrollmentRepository.findById(1L))
                                .thenReturn(Optional.of(enrollment));

                Enrollment result = enrollmentService.getEnrollment(1L, learnerId);

                assertEquals(enrollment, result);
        }

        @Test
        void getEnrollment_shouldThrowException_whenNotFound() {

                when(enrollmentRepository.findById(1L))
                                .thenReturn(Optional.empty());

                NotFoundException exception = assertThrows(
                                NotFoundException.class,
                                () -> enrollmentService.getEnrollment(1L, learnerId));

                assertEquals("Enrollment not found", exception.getMessage());
                assertEquals("NOT_FOUND", exception.getCode());
                assertEquals(HttpStatus.NOT_FOUND, exception.getStatus());
        }

        @Test
        void getEnrollment_shouldDenyAccess_whenNotOwned() {

                Enrollment enrollment = new Enrollment(99L, courseId);

                when(enrollmentRepository.findById(1L))
                                .thenReturn(Optional.of(enrollment));

                assertThrows(
                                org.springframework.security.access.AccessDeniedException.class,
                                () -> enrollmentService.getEnrollment(1L, learnerId));
        }

        @Test
        void softDeleteEnrollment_shouldDeactivateEnrollment() {

                Enrollment enrollment = new Enrollment(learnerId, courseId);

                when(enrollmentRepository.findById(1L))
                                .thenReturn(Optional.of(enrollment));

                enrollmentService.softDeleteEnrollment(1L, learnerId);

                assertFalse(enrollment.isActive());
                assertEquals(EnrollmentStatus.CANCELLED, enrollment.getStatus());

                verify(enrollmentRepository).save(enrollment);
        }

        @Test
        void softDeleteEnrollment_shouldThrowException_whenNotFound() {

                when(enrollmentRepository.findById(1L))
                                .thenReturn(Optional.empty());

                NotFoundException exception = assertThrows(
                                NotFoundException.class,
                                () -> enrollmentService.softDeleteEnrollment(1L, learnerId));

                assertEquals("Enrollment not found", exception.getMessage());
                assertEquals(HttpStatus.NOT_FOUND, exception.getStatus());

                verify(enrollmentRepository, never())
                                .save(any(Enrollment.class));
        }

        @Test
        void softDeleteEnrollment_shouldDenyAccess_whenNotOwned() {

                Enrollment enrollment = new Enrollment(99L, courseId);

                when(enrollmentRepository.findById(1L))
                                .thenReturn(Optional.of(enrollment));

                assertThrows(
                                org.springframework.security.access.AccessDeniedException.class,
                                () -> enrollmentService.softDeleteEnrollment(1L, learnerId));

                assertTrue(enrollment.isActive());
                assertEquals(EnrollmentStatus.ACTIVE, enrollment.getStatus());

                verify(enrollmentRepository, never())
                                .save(any(Enrollment.class));
        }

        @Test
        void enroll_shouldRejectInactiveLearner() {

                Long learnerId = 10L;
                Long courseId = 100L;

                when(identityService.isActiveUserWithRole(
                                learnerId, RoleName.LEARNER))
                                .thenReturn(false);

                assertThrows(
                                AccessDeniedException.class,
                                () -> enrollmentService.enroll(learnerId, courseId));

                verifyNoInteractions(enrollmentRepository);
        }

        @Test
        void enroll_shouldRejectUserWithoutLearnerRole() {

                Long trainerId = 20L;
                Long courseId = 100L;

                when(identityService.isActiveUserWithRole(
                                trainerId, RoleName.LEARNER))
                                .thenReturn(false);

                assertThrows(
                                AccessDeniedException.class,
                                () -> enrollmentService.enroll(trainerId, courseId));

                verifyNoInteractions(enrollmentRepository);
        }

        @Test
        void enroll_shouldRejectNonexistentUser() {

                Long nonexistentUserId = 999L;
                Long courseId = 100L;

                when(identityService.isActiveUserWithRole(
                                nonexistentUserId, RoleName.LEARNER))
                                .thenReturn(false);

                assertThrows(
                                AccessDeniedException.class,
                                () -> enrollmentService.enroll(
                                                nonexistentUserId, courseId));

                verifyNoInteractions(enrollmentRepository);
        }

        @Test
        void enroll_shouldRejectMissingLearnerId() {

                assertThrows(
                                AccessDeniedException.class,
                                () -> enrollmentService.enroll(null, 100L));

                verifyNoInteractions(identityService);
                verifyNoInteractions(enrollmentRepository);
        }

        @Test
        void requireActiveEnrollment_shouldReturnActiveEnrollment() {

                Enrollment enrollment = new Enrollment(learnerId, courseId);

                when(enrollmentRepository
                                .findByLearnerIdAndCourseIdAndActiveTrue(
                                                learnerId, courseId))
                                .thenReturn(Optional.of(enrollment));

                Enrollment result = enrollmentService.requireActiveEnrollment(
                                learnerId, courseId);

                assertSame(enrollment, result);

                verify(enrollmentRepository)
                                .findByLearnerIdAndCourseIdAndActiveTrue(
                                                learnerId, courseId);
        }

        @Test
        void requireActiveEnrollment_shouldRejectMissingEnrollment() {

                when(enrollmentRepository
                                .findByLearnerIdAndCourseIdAndActiveTrue(
                                                learnerId, courseId))
                                .thenReturn(Optional.empty());

                assertThrows(
                                AccessDeniedException.class,
                                () -> enrollmentService.requireActiveEnrollment(
                                                learnerId, courseId));
        }

        @Test
        void requireActiveEnrollment_shouldRejectCancelledEnrollment() {

                Enrollment enrollment = new Enrollment(learnerId, courseId);

                enrollment.setStatus(EnrollmentStatus.CANCELLED);

                when(enrollmentRepository
                                .findByLearnerIdAndCourseIdAndActiveTrue(
                                                learnerId, courseId))
                                .thenReturn(Optional.of(enrollment));

                assertThrows(
                                AccessDeniedException.class,
                                () -> enrollmentService.requireActiveEnrollment(
                                                learnerId, courseId));
        }

        @Test
        void isLearnerEnrolled_shouldReturnFalse_whenCancelled() {

                Enrollment enrollment = new Enrollment(learnerId, courseId);

                enrollment.setActive(true);
                enrollment.setStatus(EnrollmentStatus.CANCELLED);

                when(enrollmentRepository
                                .findByLearnerIdAndCourseIdAndActiveTrue(learnerId, courseId))
                                .thenReturn(Optional.of(enrollment));

                assertFalse(enrollmentService.isLearnerEnrolled(learnerId, courseId));
        }

        @Test
        void isLearnerEnrolled_shouldReturnTrue_whenCompleted() {

                Enrollment enrollment = new Enrollment(learnerId, courseId);

                enrollment.setActive(true);
                enrollment.setStatus(EnrollmentStatus.COMPLETED);

                when(enrollmentRepository
                                .findByLearnerIdAndCourseIdAndActiveTrue(learnerId, courseId))
                                .thenReturn(Optional.of(enrollment));

                assertTrue(enrollmentService.isLearnerEnrolled(learnerId, courseId));
        }
        @Test
        void rejectsIneligibleCourseBeforeEnrollmentOrNotification() {
                when(identityService.isActiveUserWithRole(learnerId, RoleName.LEARNER)).thenReturn(true);
                doThrow(new com.revature.p2.team.lms.common.exceptions.ConflictException(
                                "COURSE_NOT_PUBLISHED", "Only published courses can be enrolled in."))
                                .when(courseAccessService).requirePublishedCourse(courseId);
                assertThrows(com.revature.p2.team.lms.common.exceptions.ConflictException.class,
                                () -> enrollmentService.enroll(learnerId, courseId));
                verifyNoInteractions(enrollmentRepository, eventPublisher);
        }

        @Test
        void rejectsMissingCourseBeforeEnrollmentOrNotification() {
                when(identityService.isActiveUserWithRole(learnerId, RoleName.LEARNER)).thenReturn(true);
                doThrow(new com.revature.p2.team.lms.common.exceptions.NotFoundException("Course not found."))
                                .when(courseAccessService).requirePublishedCourse(courseId);
                assertThrows(com.revature.p2.team.lms.common.exceptions.NotFoundException.class,
                                () -> enrollmentService.enroll(learnerId, courseId));
                verifyNoInteractions(enrollmentRepository, eventPublisher);
        }

        @Test
        void notificationRecipientsExcludeCancelledEnrollmentsAndDeduplicateIds() {
                Enrollment first = new Enrollment(10L, courseId);
                Enrollment complete = new Enrollment(20L, courseId);
                complete.setStatus(EnrollmentStatus.COMPLETED);
                Enrollment cancelled = new Enrollment(30L, courseId);
                cancelled.cancel();
                when(enrollmentRepository.findByCourseIdAndActiveTrue(courseId))
                                .thenReturn(List.of(first, complete, cancelled, first));
                assertEquals(List.of(10L, 20L), enrollmentService.getEnrolledLearnerIds(courseId));
        }
}
