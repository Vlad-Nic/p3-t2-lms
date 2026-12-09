
package com.revature.p2.team.lms.enrollment;

import com.revature.p2.team.lms.common.security.CurrentUser;

import com.revature.p2.team.lms.enrollment.controller.AssessmentSubmissionController;

import com.revature.p2.team.lms.enrollment.dto.AnswerSubmissionRequest;
import com.revature.p2.team.lms.enrollment.dto.AssessmentSubmissionRequest;
import com.revature.p2.team.lms.enrollment.dto.AssessmentAttemptResponse;
import com.revature.p2.team.lms.enrollment.dto.AssessmentAttemptDetailResponse;
import com.revature.p2.team.lms.enrollment.dto.AttemptAnswerResponse;

import com.revature.p2.team.lms.enrollment.exception.AssessmentNotFoundException;
import com.revature.p2.team.lms.enrollment.exception.InvalidAssessmentStateException;
import com.revature.p2.team.lms.enrollment.exception.InvalidAssessmentInputException;
import com.revature.p2.team.lms.enrollment.exception.InvalidAssessmentConfigurationException;

import com.revature.p2.team.lms.enrollment.service.AssessmentSubmissionService;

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
import org.springframework.dao.DataIntegrityViolationException;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AssessmentSubmissionControllerTest {

    @Mock
    private AssessmentSubmissionService submissionService;

    @Mock
    private CurrentUser currentUser;

    @InjectMocks
    private AssessmentSubmissionController controller;

    private final Long learnerId = 10L;
    private final Long assessmentId = 1L;
    private final Long enrollmentId = 2L;
    private final Long attemptId = 50L;

    private AssessmentSubmissionRequest request;

    private AssessmentAttemptDetailResponse passingResponse;
    private AssessmentAttemptDetailResponse failingResponse;

    @BeforeEach
    void setUp() {

        request = new AssessmentSubmissionRequest(
                List.of(
                        new AnswerSubmissionRequest(10L, 101L),
                        new AnswerSubmissionRequest(20L, 202L)));

        LocalDateTime submittedAt =
                LocalDateTime.of(2026, 12, 1, 2, 10);

        AssessmentAttemptResponse passingAttempt =
                new AssessmentAttemptResponse(
                        attemptId,
                        assessmentId,
                        enrollmentId,
                        learnerId,
                        7,
                        10,
                        70.0,
                        true,
                        submittedAt);

        passingResponse = new AssessmentAttemptDetailResponse(
                passingAttempt,
                List.of(
                        new AttemptAnswerResponse(
                                60L, 10L, 101L, 7),
                        new AttemptAnswerResponse(
                                61L, 20L, 202L, 0)));

        AssessmentAttemptResponse failingAttempt =
                new AssessmentAttemptResponse(
                        51L,
                        assessmentId,
                        enrollmentId,
                        learnerId,
                        0,
                        10,
                        0.0,
                        false,
                        submittedAt);

        failingResponse = new AssessmentAttemptDetailResponse(
                failingAttempt,
                List.of(
                        new AttemptAnswerResponse(
                                62L, 10L, 102L, 0),
                        new AttemptAnswerResponse(
                                63L, 20L, 202L, 0)));
    }

    @Test
    void submitAssessment_shouldReturnCreated() {

        authenticateLearner();

        when(submissionService.submitAssessment(
                learnerId, assessmentId, request))
                .thenReturn(passingResponse);

        var response =
                controller.submitAssessment(
                        assessmentId, request);

        assertEquals(
                HttpStatus.CREATED,
                response.getStatusCode());

        assertEquals(
                passingResponse,
                response.getBody());
    }

    @Test
    void submitAssessment_shouldReturnPassingResult() {

        authenticateLearner();

        when(submissionService.submitAssessment(
                learnerId, assessmentId, request))
                .thenReturn(passingResponse);

        var response =
                controller.submitAssessment(
                        assessmentId, request);

        assertNotNull(response.getBody());

        var attempt = response.getBody().attempt();

        assertEquals(attemptId, attempt.id());
        assertEquals(7, attempt.score());
        assertEquals(10, attempt.maxScore());
        assertEquals(70.0, attempt.percentage());
        assertTrue(attempt.passed());
    }

    @Test
    void submitAssessment_shouldReturnCreatedForFailingResult() {

        authenticateLearner();

        request = new AssessmentSubmissionRequest(
                List.of(
                        new AnswerSubmissionRequest(10L, 102L),
                        new AnswerSubmissionRequest(20L, 202L)));

        when(submissionService.submitAssessment(
                learnerId, assessmentId, request))
                .thenReturn(failingResponse);

        var response =
                controller.submitAssessment(
                        assessmentId, request);

        assertEquals(
                HttpStatus.CREATED,
                response.getStatusCode());

        assertNotNull(response.getBody());

        assertFalse(response.getBody().attempt().passed());

        assertEquals(
                0, response.getBody().attempt().score());
    }

    @Test
    void submitAssessment_shouldReturnIndividualGradedAnswers() {

        authenticateLearner();

        when(submissionService.submitAssessment(
                learnerId, assessmentId, request))
                .thenReturn(passingResponse);

        var response =
                controller.submitAssessment(
                        assessmentId, request);

        assertNotNull(response.getBody());

        List<AttemptAnswerResponse> answers =
                response.getBody().answers();

        assertEquals(2, answers.size());

        assertEquals(
                10L, answers.getFirst().questionId());

        assertEquals(
                101L, answers.getFirst().selectedOptionId());

        assertEquals(
                7, answers.getFirst().awardedPoints());

        assertEquals(
                0, answers.getLast().awardedPoints());
    }

    @Test
    void submitAssessment_shouldUseAuthenticatedLearnerId() {

        authenticateLearner();

        when(submissionService.submitAssessment(
                learnerId, assessmentId, request))
                .thenReturn(passingResponse);

        controller.submitAssessment(
                assessmentId, request);

        InOrder order = inOrder(
                currentUser, submissionService);

        order.verify(currentUser).id();

        order.verify(submissionService)
                .submitAssessment(
                        learnerId, assessmentId, request);
    }

    @Test
    void submitAssessment_shouldRejectUnauthenticatedRequest() {

        when(currentUser.id())
                .thenThrow(
                        new AuthenticationCredentialsNotFoundException(
                                "No authenticated user"));

        assertThrows(
                AuthenticationCredentialsNotFoundException.class,
                () -> controller.submitAssessment(
                        assessmentId, request));

        verifyNoInteractions(submissionService);
    }

    @Test
    void submitAssessment_shouldRejectUnauthorizedLearner() {

        authenticateLearner();

        when(submissionService.submitAssessment(
                learnerId, assessmentId, request))
                .thenThrow(new AccessDeniedException(
                        "An active course enrollment is required."));

        assertThrows(
                AccessDeniedException.class,
                () -> controller.submitAssessment(
                        assessmentId, request));
    }

    @Test
    void submitAssessment_shouldRejectMissingAssessment() {

        authenticateLearner();

        when(submissionService.submitAssessment(
                learnerId, assessmentId, request))
                .thenThrow(new AssessmentNotFoundException(
                        "Assessment not found."));

        assertThrows(
                AssessmentNotFoundException.class,
                () -> controller.submitAssessment(
                        assessmentId, request));
    }

    @Test
    void submitAssessment_shouldRejectInvalidAssessmentState() {

        authenticateLearner();

        when(submissionService.submitAssessment(
                learnerId, assessmentId, request))
                .thenThrow(new InvalidAssessmentStateException(
                        "Only published assessments can be submitted."));

        assertThrows(
                InvalidAssessmentStateException.class,
                () -> controller.submitAssessment(
                        assessmentId, request));
    }

    @Test
    void submitAssessment_shouldRejectInvalidAnswers() {

        authenticateLearner();

        when(submissionService.submitAssessment(
                learnerId, assessmentId, request))
                .thenThrow(new InvalidAssessmentInputException(
                        "Invalid submitted answers."));

        assertThrows(
                InvalidAssessmentInputException.class,
                () -> controller.submitAssessment(
                        assessmentId, request));
    }

    @Test
    void submitAssessment_shouldRejectInvalidAssessmentConfiguration() {

        authenticateLearner();

        when(submissionService.submitAssessment(
                learnerId, assessmentId, request))
                .thenThrow(
                        new InvalidAssessmentConfigurationException(
                                "Assessment maximum score is invalid."));

        assertThrows(
                InvalidAssessmentConfigurationException.class,
                () -> controller.submitAssessment(
                        assessmentId, request));
    }

    @Test
    void submitAssessment_shouldPropagatePersistenceFailure() {

        authenticateLearner();

        when(submissionService.submitAssessment(
                learnerId, assessmentId, request))
                .thenThrow(new DataIntegrityViolationException(
                        "Attempt persistence failed."));

        assertThrows(
                DataIntegrityViolationException.class,
                () -> controller.submitAssessment(
                        assessmentId, request));
    }

    private void authenticateLearner() {

        when(currentUser.id()).thenReturn(learnerId);
    }
}
