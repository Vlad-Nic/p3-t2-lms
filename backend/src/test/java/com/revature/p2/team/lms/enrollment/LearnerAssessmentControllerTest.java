
package com.revature.p2.team.lms.enrollment;

import com.revature.p2.team.lms.common.security.CurrentUser;
import com.revature.p2.team.lms.enrollment.controller.LearnerAssessmentController;
import com.revature.p2.team.lms.enrollment.dto.AssessmentResponse;
import com.revature.p2.team.lms.enrollment.dto.LearnerAssessmentDetailResponse;
import com.revature.p2.team.lms.enrollment.dto.LearnerQuestionResponse;
import com.revature.p2.team.lms.enrollment.dto.LearnerQuestionOptionResponse;
import com.revature.p2.team.lms.enrollment.enums.AssessmentStatus;
import com.revature.p2.team.lms.enrollment.exception.AssessmentNotFoundException;
import com.revature.p2.team.lms.enrollment.service.LearnerAssessmentService;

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

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LearnerAssessmentControllerTest {

    @Mock
    private LearnerAssessmentService learnerAssessmentService;

    @Mock
    private CurrentUser currentUser;

    @InjectMocks
    private LearnerAssessmentController controller;

    private final Long learnerId = 10L;
    private final Long courseId = 100L;
    private final Long assessmentId = 1L;

    private AssessmentResponse assessmentResponse;
    private LearnerAssessmentDetailResponse detailResponse;

    @BeforeEach
    void setUp() {

        assessmentResponse = new AssessmentResponse(
                assessmentId,
                courseId,
                "Java Fundamentals",
                "Complete all questions.",
                AssessmentStatus.PUBLISHED,
                70);

        LearnerQuestionOptionResponse firstOption = new LearnerQuestionOptionResponse(
                3L, "extends", 1);

        LearnerQuestionOptionResponse secondOption = new LearnerQuestionOptionResponse(
                4L, "import", 2);

        LearnerQuestionResponse questionResponse = new LearnerQuestionResponse(
                2L,
                "Which keyword is used for inheritance?",
                5,
                1,
                List.of(firstOption, secondOption));

        detailResponse = new LearnerAssessmentDetailResponse(
                assessmentResponse,
                List.of(questionResponse));
    }

    @Test
    void getPublishedAssessments_shouldReturnOk() {

        authenticateLearner();

        when(learnerAssessmentService.getPublishedAssessments(
                learnerId, courseId))
                .thenReturn(List.of(assessmentResponse));

        var response = controller.getPublishedAssessments(courseId);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(
                List.of(assessmentResponse),
                response.getBody());

        InOrder order = inOrder(
                currentUser, learnerAssessmentService);

        order.verify(currentUser).id();

        order.verify(learnerAssessmentService)
                .getPublishedAssessments(learnerId, courseId);
    }

    @Test
    void getPublishedAssessments_shouldReturnEmptyList() {

        authenticateLearner();

        when(learnerAssessmentService.getPublishedAssessments(
                learnerId, courseId))
                .thenReturn(List.of());

        var response = controller.getPublishedAssessments(courseId);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(List.of(), response.getBody());
    }

    @Test
    void getPublishedAssessments_shouldRejectUnauthorizedLearner() {

        authenticateLearner();

        when(learnerAssessmentService.getPublishedAssessments(
                learnerId, courseId))
                .thenThrow(new AccessDeniedException(
                        "An active course enrollment is required."));

        assertThrows(
                AccessDeniedException.class,
                () -> controller.getPublishedAssessments(courseId));
    }

    @Test
    void getPublishedAssessments_shouldRejectUnauthenticatedRequest() {

        rejectAuthentication();

        assertThrows(
                AuthenticationCredentialsNotFoundException.class,
                () -> controller.getPublishedAssessments(courseId));

        verifyNoInteractions(learnerAssessmentService);
    }

    @Test
    void getAssessmentDetails_shouldReturnOk() {

        authenticateLearner();

        when(learnerAssessmentService.getAssessmentDetails(
                learnerId, assessmentId))
                .thenReturn(detailResponse);

        var response = controller.getAssessmentDetails(assessmentId);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(detailResponse, response.getBody());

        verify(learnerAssessmentService)
                .getAssessmentDetails(learnerId, assessmentId);
    }

    @Test
    void getAssessmentDetails_shouldReturnQuestionsAndOptions() {

        authenticateLearner();

        when(learnerAssessmentService.getAssessmentDetails(
                learnerId, assessmentId))
                .thenReturn(detailResponse);

        var response = controller.getAssessmentDetails(assessmentId);

        assertNotNull(response.getBody());

        LearnerAssessmentDetailResponse body = response.getBody();

        assertEquals(assessmentId, body.assessment().id());
        assertEquals(1, body.questions().size());

        LearnerQuestionResponse question = body.questions().getFirst();

        assertEquals(2L, question.id());
        assertEquals(5, question.points());
        assertEquals(2, question.options().size());

        assertEquals(
                "extends",
                question.options().getFirst().optionText());
    }

    @Test
    void getAssessmentDetails_shouldRejectMissingAssessment() {

        authenticateLearner();

        when(learnerAssessmentService.getAssessmentDetails(
                learnerId, assessmentId))
                .thenThrow(new AssessmentNotFoundException(
                        "Assessment not found."));

        assertThrows(
                AssessmentNotFoundException.class,
                () -> controller.getAssessmentDetails(assessmentId));
    }

    @Test
    void getAssessmentDetails_shouldRejectUnauthorizedLearner() {

        authenticateLearner();

        when(learnerAssessmentService.getAssessmentDetails(
                learnerId, assessmentId))
                .thenThrow(new AccessDeniedException(
                        "An active course enrollment is required."));

        assertThrows(
                AccessDeniedException.class,
                () -> controller.getAssessmentDetails(assessmentId));
    }

    @Test
    void getAssessmentDetails_shouldRejectUnauthenticatedRequest() {

        rejectAuthentication();

        assertThrows(
                AuthenticationCredentialsNotFoundException.class,
                () -> controller.getAssessmentDetails(assessmentId));

        verifyNoInteractions(learnerAssessmentService);
    }

    private void authenticateLearner() {

        when(currentUser.id()).thenReturn(learnerId);
    }

    private void rejectAuthentication() {

        when(currentUser.id())
                .thenThrow(
                        new AuthenticationCredentialsNotFoundException(
                                "No authenticated user"));
    }
}
