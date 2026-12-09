package com.revature.p2.team.lms.enrollment;

import com.revature.p2.team.lms.common.security.RoleName;
import com.revature.p2.team.lms.enrollment.service.AssessmentAccessService;
import com.revature.p2.team.lms.identity.service.IdentityService;
import com.revature.p2.team.lms.enrollment.service.EnrollmentService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.access.AccessDeniedException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AssessmentAccessServiceTest {

        @Mock
        private IdentityService identityService;

        @Mock
        private EnrollmentService enrollmentService;

        @Mock
        private com.revature.p2.team.lms.course.service.CourseAccessService courseAccessService;

        @InjectMocks
        private AssessmentAccessService accessService;

        private final Long trainerId = 10L;
        private final Long learnerId = 20L;
        private final Long courseId = 100L;

        @Test
        void requireActiveTrainer_shouldAcceptActiveTrainer() {

                when(identityService.isActiveUserWithRole(
                                trainerId, RoleName.TRAINER))
                                .thenReturn(true);

                assertDoesNotThrow(
                                () -> accessService.requireActiveTrainer(trainerId));

                verify(identityService).isActiveUserWithRole(
                                trainerId, RoleName.TRAINER);
        }

        @Test
        void requireActiveTrainer_shouldRejectMissingTrainerId() {

                assertThrows(
                                AccessDeniedException.class,
                                () -> accessService.requireActiveTrainer(null));

                verifyNoInteractions(identityService);
        }

        @Test
        void requireActiveTrainer_shouldRejectInactiveTrainer() {

                when(identityService.isActiveUserWithRole(
                                trainerId, RoleName.TRAINER))
                                .thenReturn(false);

                assertThrows(
                                AccessDeniedException.class,
                                () -> accessService.requireActiveTrainer(trainerId));
        }

        @Test
        void requireActiveTrainer_shouldRejectUserWithoutTrainerRole() {

                when(identityService.isActiveUserWithRole(
                                learnerId, RoleName.TRAINER))
                                .thenReturn(false);

                assertThrows(
                                AccessDeniedException.class,
                                () -> accessService.requireActiveTrainer(learnerId));
        }

        @Test
        void requireActiveTrainer_shouldRejectNonexistentUser() {

                Long nonexistentUserId = 999L;

                when(identityService.isActiveUserWithRole(
                                nonexistentUserId, RoleName.TRAINER))
                                .thenReturn(false);

                assertThrows(
                                AccessDeniedException.class,
                                () -> accessService.requireActiveTrainer(
                                                nonexistentUserId));
        }

        @Test
        void requireCourseManagementAccess_shouldRejectMissingTrainer() {

                assertThrows(
                                AccessDeniedException.class,
                                () -> accessService.requireCourseManagementAccess(
                                                null, courseId));

                verifyNoInteractions(identityService);
        }

        @Test
        void requireCourseManagementAccess_shouldRejectInactiveTrainer() {

                when(identityService.isActiveUserWithRole(
                                trainerId, RoleName.TRAINER))
                                .thenReturn(false);

                assertThrows(
                                AccessDeniedException.class,
                                () -> accessService.requireCourseManagementAccess(
                                                trainerId, courseId));

                verify(identityService).isActiveUserWithRole(
                                trainerId, RoleName.TRAINER);
        }

        @Test
        void requireCourseManagementAccess_shouldDenyUnverifiedAccess() {

                when(identityService.isActiveUserWithRole(
                                trainerId, RoleName.TRAINER))
                                .thenReturn(true);

                doThrow(new AccessDeniedException("You do not manage this course."))
                                .when(courseAccessService).requireTrainerCourse(trainerId, courseId);
                AccessDeniedException exception = assertThrows(
                                AccessDeniedException.class,
                                () -> accessService.requireCourseManagementAccess(trainerId, courseId));
                assertEquals("You do not manage this course.", exception.getMessage());

                verify(identityService).isActiveUserWithRole(
                                trainerId, RoleName.TRAINER);
        }

        @Test
        void requireActiveLearner_shouldAcceptActiveLearner() {

                when(identityService.isActiveUserWithRole(
                                learnerId, RoleName.LEARNER))
                                .thenReturn(true);

                assertDoesNotThrow(
                                () -> accessService.requireActiveLearner(learnerId));
        }

        @Test
        void requireActiveLearner_shouldRejectMissingLearnerId() {

                assertThrows(
                                AccessDeniedException.class,
                                () -> accessService.requireActiveLearner(null));

                verifyNoInteractions(identityService);
        }

        @Test
        void requireActiveLearner_shouldRejectInactiveLearner() {

                when(identityService.isActiveUserWithRole(
                                learnerId, RoleName.LEARNER))
                                .thenReturn(false);

                assertThrows(
                                AccessDeniedException.class,
                                () -> accessService.requireActiveLearner(learnerId));
        }

        @Test
        void requireActiveLearner_shouldRejectUserWithoutLearnerRole() {

                when(identityService.isActiveUserWithRole(
                                trainerId, RoleName.LEARNER))
                                .thenReturn(false);

                assertThrows(
                                AccessDeniedException.class,
                                () -> accessService.requireActiveLearner(trainerId));
        }

        @Test
        void requireLearnerCourseAccess_shouldAcceptEnrolledLearner() {

                when(identityService.isActiveUserWithRole(
                                learnerId, RoleName.LEARNER))
                                .thenReturn(true);

                when(enrollmentService.isLearnerEnrolled(
                                learnerId, courseId))
                                .thenReturn(true);

                assertDoesNotThrow(
                                () -> accessService.requireLearnerCourseAccess(
                                                learnerId, courseId));

                verify(enrollmentService).isLearnerEnrolled(
                                learnerId, courseId);
        }

        @Test
        void requireLearnerCourseAccess_shouldRejectUnenrolledLearner() {

                when(identityService.isActiveUserWithRole(
                                learnerId, RoleName.LEARNER))
                                .thenReturn(true);

                when(enrollmentService.isLearnerEnrolled(
                                learnerId, courseId))
                                .thenReturn(false);

                assertThrows(
                                AccessDeniedException.class,
                                () -> accessService.requireLearnerCourseAccess(
                                                learnerId, courseId));
        }

        @Test
        void requireLearnerCourseAccess_shouldRejectInactiveLearner() {

                when(identityService.isActiveUserWithRole(
                                learnerId, RoleName.LEARNER))
                                .thenReturn(false);

                assertThrows(
                                AccessDeniedException.class,
                                () -> accessService.requireLearnerCourseAccess(
                                                learnerId, courseId));

                verifyNoInteractions(enrollmentService);
        }

        @Test
        void requireActiveAdmin_shouldAllowActiveAdmin() {

                Long adminId = 30L;

                when(identityService.isActiveUserWithRole(
                                adminId, RoleName.ADMIN))
                                .thenReturn(true);

                assertDoesNotThrow(() -> accessService.requireActiveAdmin(adminId));
        }

        @Test
        void requireActiveAdmin_shouldRejectNullAdminId() {

                assertThrows(
                                AccessDeniedException.class,
                                () -> accessService.requireActiveAdmin(null));

                verifyNoInteractions(identityService);
        }

        @Test
        void requireActiveAdmin_shouldRejectInactiveAdmin() {

                Long adminId = 30L;

                when(identityService.isActiveUserWithRole(
                                adminId, RoleName.ADMIN))
                                .thenReturn(false);

                assertThrows(
                                AccessDeniedException.class,
                                () -> accessService.requireActiveAdmin(adminId));
        }

        @Test
        void requireActiveResultViewer_shouldAllowActiveAdmin() {

                Long adminId = 30L;

                when(identityService.isActiveUserWithRole(
                                adminId, RoleName.ADMIN))
                                .thenReturn(true);

                assertDoesNotThrow(() -> accessService
                                .requireActiveResultViewer(adminId));

                verify(identityService, never())
                                .isActiveUserWithRole(adminId, RoleName.TRAINER);
        }

        @Test
        void requireActiveResultViewer_shouldAllowActiveTrainer() {

                Long viewerId = 40L;

                when(identityService.isActiveUserWithRole(
                                viewerId, RoleName.ADMIN))
                                .thenReturn(false);

                when(identityService.isActiveUserWithRole(
                                viewerId, RoleName.TRAINER))
                                .thenReturn(true);

                assertDoesNotThrow(() -> accessService
                                .requireActiveResultViewer(viewerId));
        }

        @Test
        void requireActiveResultViewer_shouldRejectUnauthorizedUser() {

                Long viewerId = 40L;

                when(identityService.isActiveUserWithRole(
                                viewerId, RoleName.ADMIN))
                                .thenReturn(false);

                when(identityService.isActiveUserWithRole(
                                viewerId, RoleName.TRAINER))
                                .thenReturn(false);

                assertThrows(
                                AccessDeniedException.class,
                                () -> accessService
                                                .requireActiveResultViewer(viewerId));
        }

        @Test
        void requireActiveResultViewer_shouldRejectNullViewerId() {

                assertThrows(
                                AccessDeniedException.class,
                                () -> accessService
                                                .requireActiveResultViewer(null));

                verifyNoInteractions(identityService);
        }

        @Test
        void requireCourseResultAccess_shouldAllowAdminWithoutCourseOwnership() {

                Long adminId = 30L;
                Long resultCourseId = 100L;

                when(identityService.isActiveUserWithRole(
                                adminId, RoleName.ADMIN))
                                .thenReturn(true);

                assertDoesNotThrow(() -> accessService.requireCourseResultAccess(
                                adminId, resultCourseId));

                verify(identityService, never())
                                .isActiveUserWithRole(adminId, RoleName.TRAINER);
        }

        @Test
        void requireCourseResultAccess_shouldRejectNullViewerId() {

                assertThrows(
                                AccessDeniedException.class,
                                () -> accessService
                                                .requireCourseResultAccess(null, 100L));

                verifyNoInteractions(identityService);
        }

        @Test
        void requireCourseResultAccess_shouldDelegateTrainerAuthorization() {

                Long viewerId = 40L;
                Long resultCourseId = 100L;

                AssessmentAccessService accessServiceSpy = spy(accessService);

                when(identityService.isActiveUserWithRole(
                                viewerId, RoleName.ADMIN))
                                .thenReturn(false);

                doNothing().when(accessServiceSpy)
                                .requireCourseManagementAccess(
                                                viewerId, resultCourseId);

                assertDoesNotThrow(() -> accessServiceSpy.requireCourseResultAccess(
                                viewerId, resultCourseId));

                verify(accessServiceSpy)
                                .requireCourseManagementAccess(
                                                viewerId, resultCourseId);
        }

        @Test
        void requireCourseResultAccess_shouldPropagateTrainerAccessDenial() {

                Long viewerId = 40L;
                Long resultCourseId = 100L;

                AssessmentAccessService accessServiceSpy = spy(accessService);

                when(identityService.isActiveUserWithRole(
                                viewerId, RoleName.ADMIN))
                                .thenReturn(false);

                doThrow(new AccessDeniedException(
                                "Course management access denied."))
                                .when(accessServiceSpy)
                                .requireCourseManagementAccess(
                                                viewerId, resultCourseId);

                assertThrows(
                                AccessDeniedException.class,
                                () -> accessServiceSpy.requireCourseResultAccess(
                                                viewerId, resultCourseId));
        }
        @Test
        void activeTrainerCanManageAssignedCourse() {
                when(identityService.isActiveUserWithRole(trainerId, RoleName.TRAINER)).thenReturn(true);
                assertDoesNotThrow(() -> accessService.requireCourseManagementAccess(trainerId, courseId));
                verify(courseAccessService).requireTrainerCourse(trainerId, courseId);
        }

        @Test
        void trainerDiscoveryIsRoleCheckedAndDelegatesToM2() {
                var course = new com.revature.p2.team.lms.course.dto.CourseReference(courseId, "Java", "Java course",
                                com.revature.p2.team.lms.course.enums.CourseStatus.DRAFT);
                when(identityService.isActiveUserWithRole(trainerId, RoleName.TRAINER)).thenReturn(true);
                when(courseAccessService.getTrainerCourses(trainerId)).thenReturn(java.util.List.of(course));
                assertEquals(java.util.List.of(course), accessService.getTrainerCourses(trainerId));
        }

        @Test
        void inactiveTrainerCannotDiscoverCourses() {
                assertThrows(AccessDeniedException.class, () -> accessService.getTrainerCourses(trainerId));
                verifyNoInteractions(courseAccessService);
        }
}
