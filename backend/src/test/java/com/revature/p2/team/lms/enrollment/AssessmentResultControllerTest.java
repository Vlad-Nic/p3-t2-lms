package com.revature.p2.team.lms.enrollment;

import com.revature.p2.team.lms.common.security.CurrentUser;

import com.revature.p2.team.lms.enrollment.controller.AssessmentResultController;

import com.revature.p2.team.lms.enrollment.dto.AssessmentAttemptResponse;
import com.revature.p2.team.lms.enrollment.dto.AssessmentAttemptDetailResponse;
import com.revature.p2.team.lms.enrollment.dto.AttemptAnswerResponse;

import com.revature.p2.team.lms.enrollment.exception.AssessmentNotFoundException;
import com.revature.p2.team.lms.enrollment.exception.AssessmentAttemptNotFoundException;

import com.revature.p2.team.lms.enrollment.service.AssessmentResultService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.InOrder;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AssessmentResultControllerTest {

        @Mock
        private AssessmentResultService resultService;

        @Mock
        private CurrentUser currentUser;

        @InjectMocks
        private AssessmentResultController controller;

        private final Long trainerId = 30L;
        private final Long adminId = 40L;

        private final Long learnerId = 10L;
        private final Long otherLearnerId = 20L;

        private final Long assessmentId = 1L;
        private final Long attemptId = 50L;

        private AssessmentAttemptResponse firstAttempt;
        private AssessmentAttemptResponse secondAttempt;

        private AssessmentAttemptDetailResponse attemptDetails;

        @BeforeEach
        void setUp() {

                LocalDateTime submittedAt = LocalDateTime.of(2026, 12, 1, 9, 30);

                firstAttempt = new AssessmentAttemptResponse(
                                attemptId,
                                assessmentId,
                                2L,
                                learnerId,
                                7,
                                10,
                                70.0,
                                true,
                                submittedAt);

                secondAttempt = new AssessmentAttemptResponse(
                                51L,
                                assessmentId,
                                3L,
                                otherLearnerId,
                                3,
                                10,
                                30.0,
                                false,
                                submittedAt.plusMinutes(1));

                attemptDetails = new AssessmentAttemptDetailResponse(
                                firstAttempt,
                                List.of(
                                                new AttemptAnswerResponse(
                                                                60L, 10L, 101L, 7),
                                                new AttemptAnswerResponse(
                                                                61L, 20L, 202L, 0)));
        }

        @Test
        void getAssessmentResults_shouldReturnOk() {

                authenticateTrainer();

                when(resultService.getAssessmentResults(
                                trainerId, assessmentId))
                                .thenReturn(List.of(
                                                secondAttempt, firstAttempt));

                var response = controller.getAssessmentResults(assessmentId);

                assertEquals(HttpStatus.OK, response.getStatusCode());

                assertEquals(
                                List.of(secondAttempt, firstAttempt),
                                response.getBody());
        }

        @Test
        void getAssessmentResults_shouldSupportAdminViewerId() {

                when(currentUser.id()).thenReturn(adminId);

                when(resultService.getAssessmentResults(
                                adminId, assessmentId))
                                .thenReturn(List.of(firstAttempt));

                var response = controller.getAssessmentResults(assessmentId);

                assertEquals(HttpStatus.OK, response.getStatusCode());

                assertEquals(
                                List.of(firstAttempt),
                                response.getBody());

                verify(resultService)
                                .getAssessmentResults(adminId, assessmentId);
        }

        @Test
        void getAssessmentResults_shouldReturnEmptyList() {

                authenticateTrainer();

                when(resultService.getAssessmentResults(
                                trainerId, assessmentId))
                                .thenReturn(List.of());

                var response = controller.getAssessmentResults(assessmentId);

                assertEquals(HttpStatus.OK, response.getStatusCode());
                assertNotNull(response.getBody());
                assertTrue(response.getBody().isEmpty());
        }

        @Test
        void getAssessmentResults_shouldRejectUnauthorizedViewer() {

                authenticateTrainer();

                when(resultService.getAssessmentResults(
                                trainerId, assessmentId))
                                .thenThrow(new AccessDeniedException(
                                                "Course result access denied."));

                assertThrows(
                                AccessDeniedException.class,
                                () -> controller.getAssessmentResults(
                                                assessmentId));
        }

        @Test
        void getAssessmentResults_shouldRejectMissingAssessment() {

                authenticateTrainer();

                when(resultService.getAssessmentResults(
                                trainerId, assessmentId))
                                .thenThrow(new AssessmentNotFoundException(
                                                "Assessment not found."));

                assertThrows(
                                AssessmentNotFoundException.class,
                                () -> controller.getAssessmentResults(
                                                assessmentId));
        }

        @Test
        void getAssessmentResults_shouldRejectUnauthenticatedRequest() {

                denyAuthentication();

                assertThrows(
                                AuthenticationCredentialsNotFoundException.class,
                                () -> controller.getAssessmentResults(
                                                assessmentId));

                verifyNoInteractions(resultService);
        }

        @Test
        void getLearnerAssessmentResults_shouldReturnOk() {

                authenticateTrainer();

                when(resultService.getLearnerAssessmentResults(
                                trainerId, assessmentId, learnerId))
                                .thenReturn(List.of(firstAttempt));

                var response = controller.getLearnerAssessmentResults(
                                assessmentId, learnerId);

                assertEquals(HttpStatus.OK, response.getStatusCode());

                assertEquals(
                                List.of(firstAttempt),
                                response.getBody());
        }

        @Test
        void getLearnerAssessmentResults_shouldReturnEmptyList() {

                authenticateTrainer();

                when(resultService.getLearnerAssessmentResults(
                                trainerId, assessmentId, learnerId))
                                .thenReturn(List.of());

                var response = controller.getLearnerAssessmentResults(
                                assessmentId, learnerId);

                assertEquals(HttpStatus.OK, response.getStatusCode());
                assertNotNull(response.getBody());
                assertTrue(response.getBody().isEmpty());
        }

        @Test
        void getLearnerAssessmentResults_shouldDistinguishViewerAndLearner() {

                authenticateTrainer();

                when(resultService.getLearnerAssessmentResults(
                                trainerId, assessmentId, otherLearnerId))
                                .thenReturn(List.of(secondAttempt));

                controller.getLearnerAssessmentResults(
                                assessmentId, otherLearnerId);

                InOrder order = inOrder(
                                currentUser, resultService);

                order.verify(currentUser).id();

                order.verify(resultService)
                                .getLearnerAssessmentResults(
                                                trainerId,
                                                assessmentId,
                                                otherLearnerId);
        }

        @Test
        void getLearnerAssessmentResults_shouldRejectUnauthorizedViewer() {

                authenticateTrainer();

                when(resultService.getLearnerAssessmentResults(
                                trainerId, assessmentId, learnerId))
                                .thenThrow(new AccessDeniedException(
                                                "Course result access denied."));

                assertThrows(
                                AccessDeniedException.class,
                                () -> controller.getLearnerAssessmentResults(
                                                assessmentId, learnerId));
        }

        @Test
        void getLearnerAssessmentResults_shouldRejectMissingAssessment() {

                authenticateTrainer();

                when(resultService.getLearnerAssessmentResults(
                                trainerId, assessmentId, learnerId))
                                .thenThrow(new AssessmentNotFoundException(
                                                "Assessment not found."));

                assertThrows(
                                AssessmentNotFoundException.class,
                                () -> controller.getLearnerAssessmentResults(
                                                assessmentId, learnerId));
        }

        @Test
        void getLearnerAssessmentResults_shouldRejectUnauthenticatedRequest() {

                denyAuthentication();

                assertThrows(
                                AuthenticationCredentialsNotFoundException.class,
                                () -> controller.getLearnerAssessmentResults(
                                                assessmentId, learnerId));

                verifyNoInteractions(resultService);
        }

        @Test
        void getAttemptDetails_shouldReturnOk() {

                authenticateTrainer();

                when(resultService.getAttemptDetails(
                                trainerId, attemptId))
                                .thenReturn(attemptDetails);

                var response = controller.getAttemptDetails(attemptId);

                assertEquals(HttpStatus.OK, response.getStatusCode());
                assertEquals(attemptDetails, response.getBody());
        }

        @Test
        void getAttemptDetails_shouldSupportAdminViewerId() {

                when(currentUser.id()).thenReturn(adminId);

                when(resultService.getAttemptDetails(
                                adminId, attemptId))
                                .thenReturn(attemptDetails);

                var response = controller.getAttemptDetails(attemptId);

                assertEquals(HttpStatus.OK, response.getStatusCode());
                assertEquals(attemptDetails, response.getBody());

                verify(resultService)
                                .getAttemptDetails(adminId, attemptId);
        }

        @Test
        void getAttemptDetails_shouldReturnGradedAnswers() {

                authenticateTrainer();

                when(resultService.getAttemptDetails(
                                trainerId, attemptId))
                                .thenReturn(attemptDetails);

                var response = controller.getAttemptDetails(attemptId);

                assertNotNull(response.getBody());

                assertEquals(
                                learnerId,
                                response.getBody().attempt().learnerId());

                assertEquals(2, response.getBody().answers().size());

                assertEquals(
                                7,
                                response.getBody().answers()
                                                .getFirst().awardedPoints());

                assertEquals(
                                0,
                                response.getBody().answers()
                                                .getLast().awardedPoints());
        }

        @Test
        void getAttemptDetails_shouldRejectMissingAttempt() {

                authenticateTrainer();

                when(resultService.getAttemptDetails(
                                trainerId, attemptId))
                                .thenThrow(new AssessmentAttemptNotFoundException(
                                                "Assessment attempt not found."));

                assertThrows(
                                AssessmentAttemptNotFoundException.class,
                                () -> controller.getAttemptDetails(attemptId));
        }

        @Test
        void getAttemptDetails_shouldRejectUnauthorizedViewer() {

                authenticateTrainer();

                when(resultService.getAttemptDetails(
                                trainerId, attemptId))
                                .thenThrow(new AccessDeniedException(
                                                "Course result access denied."));

                assertThrows(
                                AccessDeniedException.class,
                                () -> controller.getAttemptDetails(attemptId));
        }

        @Test
        void getAttemptDetails_shouldRejectUnauthenticatedRequest() {

                denyAuthentication();

                assertThrows(
                                AuthenticationCredentialsNotFoundException.class,
                                () -> controller.getAttemptDetails(attemptId));

                verifyNoInteractions(resultService);
        }

        private void authenticateTrainer() {

                when(currentUser.id()).thenReturn(trainerId);
        }

        private void denyAuthentication() {

                when(currentUser.id())
                                .thenThrow(
                                                new AuthenticationCredentialsNotFoundException(
                                                                "No authenticated user"));
        }
        @Test
        void adminDiscoveryUsesAuthenticatedId() {
                when(currentUser.id()).thenReturn(adminId);
                when(resultService.getAdminAssessments(adminId)).thenReturn(List.of());
                assertEquals(List.of(), controller.getAdminAssessments().getBody());
                verify(resultService).getAdminAssessments(adminId);
        }
}
