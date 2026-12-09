
package com.revature.p2.team.lms.enrollment;

import com.revature.p2.team.lms.common.security.CurrentUser;
import com.revature.p2.team.lms.enrollment.controller.QuestionController;
import com.revature.p2.team.lms.enrollment.dto.*;
import com.revature.p2.team.lms.enrollment.exception.*;
import com.revature.p2.team.lms.enrollment.service.QuestionManagementService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class QuestionControllerTest {

    @Mock
    private QuestionManagementService managementService;

    @Mock
    private CurrentUser currentUser;

    @InjectMocks
    private QuestionController controller;

    private final Long trainerId = 10L;
    private final Long assessmentId = 1L;
    private final Long questionId = 2L;
    private final Long optionId = 3L;

    private QuestionRequest questionRequest;
    private QuestionResponse questionResponse;

    private QuestionOptionRequest optionRequest;
    private QuestionOptionResponse optionResponse;

    @BeforeEach
    void setUp() {

        questionRequest = new QuestionRequest(
                "Which keyword is used for inheritance?",
                5,
                1);

        questionResponse = new QuestionResponse(
                questionId,
                assessmentId,
                questionRequest.questionText(),
                5,
                1);

        optionRequest = new QuestionOptionRequest(
                "extends",
                true,
                1);

        optionResponse = new QuestionOptionResponse(
                optionId,
                questionId,
                "extends",
                true,
                1);
    }

    @Test
    void addQuestion_shouldReturnCreated() {

        authenticateTrainer();

        when(managementService.addQuestion(
                trainerId, assessmentId, questionRequest))
                .thenReturn(questionResponse);

        var response = controller.addQuestion(
                assessmentId, questionRequest);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertEquals(questionResponse, response.getBody());

        verify(managementService).addQuestion(
                trainerId, assessmentId, questionRequest);
    }

    @Test
    void getQuestions_shouldReturnOk() {

        authenticateTrainer();

        when(managementService.getQuestions(
                trainerId, assessmentId))
                .thenReturn(List.of(questionResponse));

        var response = controller.getQuestions(assessmentId);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(List.of(questionResponse), response.getBody());
    }

    @Test
    void getQuestions_shouldReturnEmptyList() {

        authenticateTrainer();

        when(managementService.getQuestions(
                trainerId, assessmentId))
                .thenReturn(List.of());

        var response = controller.getQuestions(assessmentId);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(List.of(), response.getBody());
    }

    @Test
    void updateQuestion_shouldReturnOk() {

        authenticateTrainer();

        when(managementService.updateQuestion(
                trainerId, questionId, questionRequest))
                .thenReturn(questionResponse);

        var response = controller.updateQuestion(
                questionId, questionRequest);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(questionResponse, response.getBody());
    }

    @Test
    void deleteQuestion_shouldReturnNoContent() {

        authenticateTrainer();

        var response = controller.deleteQuestion(questionId);

        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
        assertNull(response.getBody());

        verify(managementService).deleteQuestion(
                trainerId, questionId);
    }

    @Test
    void addOption_shouldReturnCreated() {

        authenticateTrainer();

        when(managementService.addOption(
                trainerId, questionId, optionRequest))
                .thenReturn(optionResponse);

        var response = controller.addOption(
                questionId, optionRequest);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertEquals(optionResponse, response.getBody());
    }

    @Test
    void getOptions_shouldReturnOk() {

        authenticateTrainer();

        when(managementService.getOptions(
                trainerId, questionId))
                .thenReturn(List.of(optionResponse));

        var response = controller.getOptions(questionId);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(List.of(optionResponse), response.getBody());
    }

    @Test
    void getOptions_shouldReturnEmptyList() {

        authenticateTrainer();

        when(managementService.getOptions(
                trainerId, questionId))
                .thenReturn(List.of());

        var response = controller.getOptions(questionId);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(List.of(), response.getBody());
    }

    @Test
    void updateOption_shouldReturnOk() {

        authenticateTrainer();

        when(managementService.updateOption(
                trainerId, optionId, optionRequest))
                .thenReturn(optionResponse);

        var response = controller.updateOption(
                optionId, optionRequest);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(optionResponse, response.getBody());
    }

    @Test
    void deleteOption_shouldReturnNoContent() {

        authenticateTrainer();

        var response = controller.deleteOption(optionId);

        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
        assertNull(response.getBody());

        verify(managementService).deleteOption(
                trainerId, optionId);
    }

    @Test
    void addQuestion_shouldPropagateAccessDeniedException() {

        authenticateTrainer();

        when(managementService.addQuestion(
                trainerId, assessmentId, questionRequest))
                .thenThrow(new AccessDeniedException("Access denied."));

        assertThrows(
                AccessDeniedException.class,
                () -> controller.addQuestion(
                        assessmentId, questionRequest));
    }

    @Test
    void getQuestions_shouldPropagateAssessmentNotFoundException() {

        authenticateTrainer();

        when(managementService.getQuestions(
                trainerId, assessmentId))
                .thenThrow(new AssessmentNotFoundException(
                        "Assessment not found."));

        assertThrows(
                AssessmentNotFoundException.class,
                () -> controller.getQuestions(assessmentId));
    }

    @Test
    void updateQuestion_shouldPropagateQuestionNotFoundException() {

        authenticateTrainer();

        when(managementService.updateQuestion(
                trainerId, questionId, questionRequest))
                .thenThrow(new QuestionNotFoundException(
                        "Question not found."));

        assertThrows(
                QuestionNotFoundException.class,
                () -> controller.updateQuestion(
                        questionId, questionRequest));
    }

    @Test
    void deleteQuestion_shouldPropagateInvalidAssessmentState() {

        authenticateTrainer();

        doThrow(new InvalidAssessmentStateException(
                "Only draft assessments can be modified."))
                .when(managementService)
                .deleteQuestion(trainerId, questionId);

        assertThrows(
                InvalidAssessmentStateException.class,
                () -> controller.deleteQuestion(questionId));
    }

    @Test
    void addOption_shouldPropagateAccessDeniedException() {

        authenticateTrainer();

        when(managementService.addOption(
                trainerId, questionId, optionRequest))
                .thenThrow(new AccessDeniedException("Access denied."));

        assertThrows(
                AccessDeniedException.class,
                () -> controller.addOption(
                        questionId, optionRequest));
    }

    @Test
    void updateOption_shouldPropagateOptionNotFoundException() {

        authenticateTrainer();

        when(managementService.updateOption(
                trainerId, optionId, optionRequest))
                .thenThrow(new QuestionOptionNotFoundException(
                        "Question option not found."));

        assertThrows(
                QuestionOptionNotFoundException.class,
                () -> controller.updateOption(
                        optionId, optionRequest));
    }

    @Test
    void addQuestion_shouldRejectUnauthenticatedRequest() {

        rejectAuthentication();

        assertThrows(
                AuthenticationCredentialsNotFoundException.class,
                () -> controller.addQuestion(
                        assessmentId, questionRequest));

        verifyNoInteractions(managementService);
    }

    @Test
    void deleteOption_shouldRejectUnauthenticatedRequest() {

        rejectAuthentication();

        assertThrows(
                AuthenticationCredentialsNotFoundException.class,
                () -> controller.deleteOption(optionId));

        verifyNoInteractions(managementService);
    }

    private void authenticateTrainer() {

        when(currentUser.id()).thenReturn(trainerId);
    }

    private void rejectAuthentication() {

        when(currentUser.id())
                .thenThrow(
                        new AuthenticationCredentialsNotFoundException(
                                "No authenticated user"));
    }
}
