package com.revature.p2.team.lms.enrollment;

import com.revature.p2.team.lms.common.security.CurrentUser;

import com.revature.p2.team.lms.enrollment.controller.LearnerAttemptController;

import com.revature.p2.team.lms.enrollment.dto.AssessmentAttemptResponse;
import com.revature.p2.team.lms.enrollment.dto.AssessmentAttemptDetailResponse;
import com.revature.p2.team.lms.enrollment.dto.AttemptAnswerResponse;

import com.revature.p2.team.lms.enrollment.exception.AssessmentAttemptNotFoundException;

import com.revature.p2.team.lms.enrollment.service.LearnerAttemptService;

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
class LearnerAttemptControllerTest {

        @Mock
        private LearnerAttemptService learnerAttemptService;

        @Mock
        private CurrentUser currentUser;

        @InjectMocks
        private LearnerAttemptController controller;

        private final Long learnerId = 10L;
        private final Long assessmentId = 1L;
        private final Long attemptId = 50L;

        private AssessmentAttemptResponse passingAttempt;
        private AssessmentAttemptResponse failingAttempt;

        private AssessmentAttemptDetailResponse attemptDetails;

        @BeforeEach
        void setUp() {

                LocalDateTime submittedAt = LocalDateTime.of(2026, 12, 1, 9, 30);

                passingAttempt = new AssessmentAttemptResponse(
                                attemptId,
                                assessmentId,
                                2L,
                                learnerId,
                                7,
                                10,
                                70.0,
                                true,
                                submittedAt);

                failingAttempt = new AssessmentAttemptResponse(
                                49L,
                                assessmentId,
                                2L,
                                learnerId,
                                3,
                                10,
                                30.0,
                                false,
                                submittedAt.minusDays(1));

                attemptDetails = new AssessmentAttemptDetailResponse(
                                passingAttempt,
                                List.of(
                                                new AttemptAnswerResponse(
                                                                60L, 10L, 101L, 7),
                                                new AttemptAnswerResponse(
                                                                61L, 20L, 202L, 0)));
        }

        @Test
        void getLearnerAttempts_shouldReturnOk() {

                authenticateLearner();

                when(learnerAttemptService.getLearnerAttempts(learnerId))
                                .thenReturn(List.of(
                                                passingAttempt, failingAttempt));

                var response = controller.getLearnerAttempts();

                assertEquals(HttpStatus.OK, response.getStatusCode());

                assertEquals(
                                List.of(passingAttempt, failingAttempt),
                                response.getBody());
        }

        @Test
        void getLearnerAttempts_shouldReturnEmptyList() {

                authenticateLearner();

                when(learnerAttemptService.getLearnerAttempts(learnerId))
                                .thenReturn(List.of());

                var response = controller.getLearnerAttempts();

                assertEquals(HttpStatus.OK, response.getStatusCode());
                assertNotNull(response.getBody());
                assertTrue(response.getBody().isEmpty());
        }

        @Test
        void getLearnerAttempts_shouldUseAuthenticatedLearnerId() {

                authenticateLearner();

                when(learnerAttemptService.getLearnerAttempts(learnerId))
                                .thenReturn(List.of());

                controller.getLearnerAttempts();

                InOrder order = inOrder(
                                currentUser, learnerAttemptService);

                order.verify(currentUser).id();

                order.verify(learnerAttemptService)
                                .getLearnerAttempts(learnerId);
        }

        @Test
        void getLearnerAttempts_shouldRejectInactiveLearner() {

                authenticateLearner();

                when(learnerAttemptService.getLearnerAttempts(learnerId))
                                .thenThrow(new AccessDeniedException(
                                                "An active learner account is required."));

                assertThrows(
                                AccessDeniedException.class,
                                controller::getLearnerAttempts);
        }

        @Test
        void getLearnerAttempts_shouldRejectUnauthenticatedRequest() {

                denyAuthentication();

                assertThrows(
                                AuthenticationCredentialsNotFoundException.class,
                                controller::getLearnerAttempts);

                verifyNoInteractions(learnerAttemptService);
        }

        @Test
        void getAssessmentAttempts_shouldReturnOk() {

                authenticateLearner();

                when(learnerAttemptService.getAssessmentAttempts(
                                learnerId, assessmentId))
                                .thenReturn(List.of(
                                                passingAttempt, failingAttempt));

                var response = controller.getAssessmentAttempts(assessmentId);

                assertEquals(HttpStatus.OK, response.getStatusCode());

                assertEquals(
                                List.of(passingAttempt, failingAttempt),
                                response.getBody());
        }

        @Test
        void getAssessmentAttempts_shouldReturnEmptyList() {

                authenticateLearner();

                when(learnerAttemptService.getAssessmentAttempts(
                                learnerId, assessmentId))
                                .thenReturn(List.of());

                var response = controller.getAssessmentAttempts(assessmentId);

                assertEquals(HttpStatus.OK, response.getStatusCode());
                assertNotNull(response.getBody());
                assertTrue(response.getBody().isEmpty());
        }

        @Test
        void getAssessmentAttempts_shouldRejectInactiveLearner() {

                authenticateLearner();

                when(learnerAttemptService.getAssessmentAttempts(
                                learnerId, assessmentId))
                                .thenThrow(new AccessDeniedException(
                                                "An active learner account is required."));

                assertThrows(
                                AccessDeniedException.class,
                                () -> controller.getAssessmentAttempts(
                                                assessmentId));
        }

        @Test
        void getAssessmentAttempts_shouldRejectUnauthenticatedRequest() {

                denyAuthentication();

                assertThrows(
                                AuthenticationCredentialsNotFoundException.class,
                                () -> controller.getAssessmentAttempts(
                                                assessmentId));

                verifyNoInteractions(learnerAttemptService);
        }

        @Test
        void getAttemptDetails_shouldReturnOk() {

                authenticateLearner();

                when(learnerAttemptService.getAttemptDetails(
                                learnerId, attemptId))
                                .thenReturn(attemptDetails);

                var response = controller.getAttemptDetails(attemptId);

                assertEquals(HttpStatus.OK, response.getStatusCode());
                assertEquals(attemptDetails, response.getBody());
        }

        @Test
        void getAttemptDetails_shouldReturnGradedAnswers() {

                authenticateLearner();

                when(learnerAttemptService.getAttemptDetails(
                                learnerId, attemptId))
                                .thenReturn(attemptDetails);

                var response = controller.getAttemptDetails(attemptId);

                assertNotNull(response.getBody());

                assertEquals(
                                attemptId, response.getBody().attempt().id());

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

                authenticateLearner();

                when(learnerAttemptService.getAttemptDetails(
                                learnerId, attemptId))
                                .thenThrow(new AssessmentAttemptNotFoundException(
                                                "Assessment attempt not found."));

                assertThrows(
                                AssessmentAttemptNotFoundException.class,
                                () -> controller.getAttemptDetails(attemptId));
        }

        @Test
        void getAttemptDetails_shouldRejectUnauthorizedAccess() {

                authenticateLearner();

                when(learnerAttemptService.getAttemptDetails(
                                learnerId, attemptId))
                                .thenThrow(new AccessDeniedException(
                                                "You do not have access to this attempt."));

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

                verifyNoInteractions(learnerAttemptService);
        }

        private void authenticateLearner() {

                when(currentUser.id()).thenReturn(learnerId);
        }

        private void denyAuthentication() {

                when(currentUser.id())
                                .thenThrow(
                                                new AuthenticationCredentialsNotFoundException(
                                                                "No authenticated user"));
        }
}
