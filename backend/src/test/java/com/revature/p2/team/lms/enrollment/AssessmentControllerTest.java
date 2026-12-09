package com.revature.p2.team.lms.enrollment;

import com.revature.p2.team.lms.common.security.CurrentUser;
import com.revature.p2.team.lms.enrollment.controller.AssessmentController;
import com.revature.p2.team.lms.enrollment.dto.*;
import com.revature.p2.team.lms.enrollment.enums.AssessmentStatus;
import com.revature.p2.team.lms.enrollment.exception.AssessmentNotFoundException;
import com.revature.p2.team.lms.enrollment.exception.InvalidAssessmentStateException;
import com.revature.p2.team.lms.enrollment.model.Assessment;
import com.revature.p2.team.lms.enrollment.service.AssessmentService;
import com.revature.p2.team.lms.enrollment.service.AssessmentAccessService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AssessmentControllerTest {

        @Mock
        private AssessmentService assessmentService;

        @Mock
        private AssessmentAccessService assessmentAccessService;

        @Mock
        private CurrentUser currentUser;

        @InjectMocks
        private AssessmentController assessmentController;

        private final Long trainerId = 10L;
        private final Long courseId = 100L;
        private final Long assessmentId = 1L;

        private Assessment assessment;
        private AssessmentRequest request;

        @BeforeEach
        void setUp() {

                assessment = new Assessment(
                                courseId, "Java Fundamentals");

                assessment.setDescription("Complete all questions.");

                ReflectionTestUtils.setField(
                                assessment, "id", assessmentId);

                request = new AssessmentRequest(
                                "Java Fundamentals",
                                "Complete all questions.",
                                70);
        }

        @Test
        void createAssessment_shouldReturnCreatedAssessment() {

                when(currentUser.id()).thenReturn(trainerId);

                when(assessmentService.createAssessment(
                                courseId,
                                request.title(),
                                request.description(),
                                request.passingPercentage()))
                                .thenReturn(assessment);

                var response = assessmentController.createAssessment(courseId, request);

                assertEquals(HttpStatus.CREATED, response.getStatusCode());
                assertNotNull(response.getBody());
                assertEquals(assessmentId, response.getBody().id());
                assertEquals(courseId, response.getBody().courseId());

                var order = inOrder(
                                assessmentAccessService, assessmentService);

                order.verify(assessmentAccessService)
                                .requireCourseManagementAccess(trainerId, courseId);

                order.verify(assessmentService).createAssessment(
                                courseId,
                                request.title(),
                                request.description(),
                                request.passingPercentage());
        }

        @Test
        void createAssessment_shouldRejectUnauthorizedTrainer() {

                when(currentUser.id()).thenReturn(trainerId);

                doThrow(new AccessDeniedException("Access denied."))
                                .when(assessmentAccessService)
                                .requireCourseManagementAccess(trainerId, courseId);

                assertThrows(
                                AccessDeniedException.class,
                                () -> assessmentController.createAssessment(courseId, request));

                verifyNoInteractions(assessmentService);
        }

        @Test
        void createAssessment_shouldRejectMissingTrainerIdentity() {

                when(currentUser.id())
                                .thenThrow(new AuthenticationCredentialsNotFoundException("No authenticated user"));

                assertThrows(
                                AuthenticationCredentialsNotFoundException.class,
                                () -> assessmentController.createAssessment(courseId, request));

                verifyNoInteractions(
                                assessmentService,
                                assessmentAccessService);
        }

        @Test
        void getCourseAssessments_shouldReturnAssessmentList() {

                when(currentUser.id()).thenReturn(trainerId);

                when(assessmentService.getCourseAssessments(courseId))
                                .thenReturn(List.of(assessment));

                var response = assessmentController.getCourseAssessments(courseId);

                assertEquals(HttpStatus.OK, response.getStatusCode());
                assertNotNull(response.getBody());
                assertEquals(1, response.getBody().size());

                assertEquals(
                                assessmentId,
                                response.getBody().getFirst().id());

                verify(assessmentAccessService)
                                .requireCourseManagementAccess(trainerId, courseId);
        }

        @Test
        void getCourseAssessments_shouldReturnEmptyList() {

                when(currentUser.id()).thenReturn(trainerId);

                when(assessmentService.getCourseAssessments(courseId))
                                .thenReturn(List.of());

                var response = assessmentController.getCourseAssessments(courseId);

                assertEquals(HttpStatus.OK, response.getStatusCode());
                assertNotNull(response.getBody());
                assertTrue(response.getBody().isEmpty());
        }

        @Test
        void getAssessment_shouldReturnTrainerAssessmentDetails() {

                when(currentUser.id()).thenReturn(trainerId);

                var details = new TrainerAssessmentDetailResponse(
                                AssessmentResponse.from(assessment),
                                List.of());

                when(assessmentService.getAssessment(assessmentId))
                                .thenReturn(assessment);

                when(assessmentService
                                .getTrainerAssessmentDetails(assessmentId))
                                .thenReturn(details);

                var response = assessmentController.getAssessment(assessmentId);

                assertEquals(HttpStatus.OK, response.getStatusCode());
                assertSame(details, response.getBody());

                verify(assessmentAccessService)
                                .requireCourseManagementAccess(trainerId, courseId);
        }

        @Test
        void getAssessment_shouldRejectUnauthorizedTrainer() {

                when(currentUser.id()).thenReturn(trainerId);

                when(assessmentService.getAssessment(assessmentId))
                                .thenReturn(assessment);

                doThrow(new AccessDeniedException("Access denied."))
                                .when(assessmentAccessService)
                                .requireCourseManagementAccess(trainerId, courseId);

                assertThrows(
                                AccessDeniedException.class,
                                () -> assessmentController.getAssessment(assessmentId));

                verify(assessmentService, never())
                                .getTrainerAssessmentDetails(anyLong());
        }

        @Test
        void getAssessment_shouldPropagateNotFoundException() {

                when(currentUser.id()).thenReturn(trainerId);

                when(assessmentService.getAssessment(assessmentId))
                                .thenThrow(new AssessmentNotFoundException(
                                                "Assessment not found."));

                assertThrows(
                                AssessmentNotFoundException.class,
                                () -> assessmentController.getAssessment(assessmentId));

                verifyNoInteractions(assessmentAccessService);
        }

        @Test
        void updateAssessment_shouldReturnUpdatedAssessment() {

                when(currentUser.id()).thenReturn(trainerId);

                AssessmentRequest updateRequest = new AssessmentRequest(
                                "Advanced Java", "Updated description", 80);

                Assessment updatedAssessment = new Assessment(courseId, "Advanced Java");

                updatedAssessment.setDescription("Updated description");
                updatedAssessment.setPassingPercentage(80);

                ReflectionTestUtils.setField(
                                updatedAssessment, "id", assessmentId);

                when(assessmentService.getAssessment(assessmentId))
                                .thenReturn(assessment);

                when(assessmentService.updateAssessment(
                                assessmentId,
                                updateRequest.title(),
                                updateRequest.description(),
                                updateRequest.passingPercentage()))
                                .thenReturn(updatedAssessment);

                var response = assessmentController.updateAssessment(assessmentId, updateRequest);

                assertEquals(HttpStatus.OK, response.getStatusCode());
                assertNotNull(response.getBody());
                assertEquals("Advanced Java", response.getBody().title());
                assertEquals(80, response.getBody().passingPercentage());

                verify(assessmentAccessService)
                                .requireCourseManagementAccess(trainerId, courseId);
        }

        @Test
        void updateAssessment_shouldRejectUnauthorizedTrainer() {

                when(currentUser.id()).thenReturn(trainerId);

                when(assessmentService.getAssessment(assessmentId))
                                .thenReturn(assessment);

                doThrow(new AccessDeniedException("Access denied."))
                                .when(assessmentAccessService)
                                .requireCourseManagementAccess(trainerId, courseId);

                assertThrows(
                                AccessDeniedException.class,
                                () -> assessmentController.updateAssessment(assessmentId, request));

                verify(assessmentService, never())
                                .updateAssessment(
                                                anyLong(), anyString(), any(), anyInt());
        }

        @Test
        void deleteAssessment_shouldReturnNoContent() {

                when(currentUser.id()).thenReturn(trainerId);

                when(assessmentService.getAssessment(assessmentId))
                                .thenReturn(assessment);

                var response = assessmentController.deleteAssessment(assessmentId);

                assertEquals(
                                HttpStatus.NO_CONTENT,
                                response.getStatusCode());

                assertNull(response.getBody());

                verify(assessmentAccessService)
                                .requireCourseManagementAccess(trainerId, courseId);

                verify(assessmentService)
                                .softDeleteAssessment(assessmentId);
        }

        @Test
        void deleteAssessment_shouldRejectUnauthorizedTrainer() {

                when(currentUser.id()).thenReturn(trainerId);

                when(assessmentService.getAssessment(assessmentId))
                                .thenReturn(assessment);

                doThrow(new AccessDeniedException("Access denied."))
                                .when(assessmentAccessService)
                                .requireCourseManagementAccess(trainerId, courseId);

                assertThrows(
                                AccessDeniedException.class,
                                () -> assessmentController.deleteAssessment(assessmentId));

                verify(assessmentService, never())
                                .softDeleteAssessment(anyLong());
        }

        @Test
        void publishAssessment_shouldReturnPublishedAssessment() {

                when(currentUser.id()).thenReturn(trainerId);

                when(assessmentService.getAssessment(assessmentId))
                                .thenReturn(assessment);

                when(assessmentService.publishAssessment(assessmentId))
                                .thenAnswer(invocation -> {

                                        assessment.setStatus(AssessmentStatus.PUBLISHED);

                                        return assessment;
                                });

                var response = assessmentController.publishAssessment(assessmentId);

                assertEquals(HttpStatus.OK, response.getStatusCode());
                assertNotNull(response.getBody());

                assertEquals(
                                AssessmentStatus.PUBLISHED,
                                response.getBody().status());

                verify(assessmentAccessService)
                                .requireCourseManagementAccess(trainerId, courseId);
        }

        @Test
        void publishAssessment_shouldPropagateInvalidStateException() {

                when(currentUser.id()).thenReturn(trainerId);

                when(assessmentService.getAssessment(assessmentId))
                                .thenReturn(assessment);

                when(assessmentService.publishAssessment(assessmentId))
                                .thenThrow(new InvalidAssessmentStateException(
                                                "Only draft assessments can be published."));

                assertThrows(
                                InvalidAssessmentStateException.class,
                                () -> assessmentController.publishAssessment(assessmentId));
        }

        @Test
        void publishAssessment_shouldRejectUnauthorizedTrainer() {

                when(currentUser.id()).thenReturn(trainerId);

                when(assessmentService.getAssessment(assessmentId))
                                .thenReturn(assessment);

                doThrow(new AccessDeniedException("Access denied."))
                                .when(assessmentAccessService)
                                .requireCourseManagementAccess(trainerId, courseId);

                assertThrows(
                                AccessDeniedException.class,
                                () -> assessmentController.publishAssessment(assessmentId));

                verify(assessmentService, never())
                                .publishAssessment(anyLong());
        }

        @Test
        void closeAssessment_shouldReturnClosedAssessment() {

                when(currentUser.id()).thenReturn(trainerId);

                assessment.setStatus(AssessmentStatus.PUBLISHED);

                when(assessmentService.getAssessment(assessmentId))
                                .thenReturn(assessment);

                when(assessmentService.closeAssessment(assessmentId))
                                .thenAnswer(invocation -> {

                                        assessment.setStatus(AssessmentStatus.CLOSED);

                                        return assessment;
                                });

                var response = assessmentController.closeAssessment(assessmentId);

                assertEquals(HttpStatus.OK, response.getStatusCode());
                assertNotNull(response.getBody());

                assertEquals(
                                AssessmentStatus.CLOSED,
                                response.getBody().status());

                verify(assessmentAccessService)
                                .requireCourseManagementAccess(trainerId, courseId);
        }

        @Test
        void closeAssessment_shouldRejectUnauthorizedTrainer() {

                when(currentUser.id()).thenReturn(trainerId);

                when(assessmentService.getAssessment(assessmentId))
                                .thenReturn(assessment);

                doThrow(new AccessDeniedException("Access denied."))
                                .when(assessmentAccessService)
                                .requireCourseManagementAccess(trainerId, courseId);

                assertThrows(
                                AccessDeniedException.class,
                                () -> assessmentController.closeAssessment(assessmentId));

                verify(assessmentService, never())
                                .closeAssessment(anyLong());
        }

        @Test
        void getAssessment_shouldRejectMissingTrainerIdentity() {

                when(currentUser.id())
                                .thenThrow(new AuthenticationCredentialsNotFoundException("No authenticated user"));

                assertThrows(
                                AuthenticationCredentialsNotFoundException.class,
                                () -> assessmentController.getAssessment(assessmentId));

                verifyNoInteractions(
                                assessmentService,
                                assessmentAccessService);
        }
        @Test
        void trainerCourseEndpointUsesAuthenticatedTrainer() {
                var course = new com.revature.p2.team.lms.course.dto.CourseReference(courseId, "Java", "Java course",
                                com.revature.p2.team.lms.course.enums.CourseStatus.DRAFT);
                when(currentUser.id()).thenReturn(trainerId);
                when(assessmentAccessService.getTrainerCourses(trainerId)).thenReturn(List.of(course));
                assertEquals(List.of(course), assessmentController.getTrainerCourses().getBody());
        }
}
