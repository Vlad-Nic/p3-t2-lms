
package com.revature.p2.team.lms.enrollment;

import com.revature.p2.team.lms.enrollment.dto.*;
import com.revature.p2.team.lms.enrollment.model.*;
import com.revature.p2.team.lms.enrollment.service.AssessmentService;
import com.revature.p2.team.lms.enrollment.service.AssessmentAccessService;
import com.revature.p2.team.lms.enrollment.service.QuestionManagementService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.InOrder;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class QuestionManagementServiceTest {

    @Mock
    private AssessmentService assessmentService;

    @Mock
    private AssessmentAccessService assessmentAccessService;

    @InjectMocks
    private QuestionManagementService managementService;

    private final Long trainerId = 10L;
    private final Long courseId = 100L;
    private final Long assessmentId = 1L;
    private final Long questionId = 2L;
    private final Long optionId = 3L;

    private Assessment assessment;
    private Question question;
    private QuestionOption option;

    private QuestionRequest questionRequest;
    private QuestionOptionRequest optionRequest;

    @BeforeEach
    void setUp() {

        assessment = new Assessment(
                courseId, "Java Fundamentals");

        question = new Question(
                assessment, "Which keyword is used for inheritance?", 1);

        question.setPoints(5);

        option = new QuestionOption(
                question, "extends", true, 1);

        ReflectionTestUtils.setField(
                assessment, "id", assessmentId);

        ReflectionTestUtils.setField(
                question, "id", questionId);

        ReflectionTestUtils.setField(
                option, "id", optionId);

        questionRequest = new QuestionRequest(
                question.getQuestionText(), 5, 1);

        optionRequest = new QuestionOptionRequest(
                "extends", true, 1);
    }

    @Test
    void addQuestion_shouldAuthorizeAndReturnResponse() {

        when(assessmentService.getAssessment(assessmentId))
                .thenReturn(assessment);

        when(assessmentService.addQuestion(
                assessmentId,
                questionRequest.questionText(),
                5,
                1))
                .thenReturn(question);

        QuestionResponse response = managementService.addQuestion(
                trainerId, assessmentId, questionRequest);

        assertEquals(questionId, response.id());
        assertEquals(assessmentId, response.assessmentId());
        assertEquals(5, response.points());

        InOrder order = inOrder(
                assessmentService, assessmentAccessService);

        order.verify(assessmentService)
                .getAssessment(assessmentId);

        order.verify(assessmentAccessService)
                .requireCourseManagementAccess(trainerId, courseId);

        order.verify(assessmentService)
                .addQuestion(
                        assessmentId,
                        questionRequest.questionText(),
                        5,
                        1);
    }

    @Test
    void getQuestions_shouldReturnQuestionResponses() {

        when(assessmentService.getAssessment(assessmentId))
                .thenReturn(assessment);

        when(assessmentService.getQuestions(assessmentId))
                .thenReturn(List.of(question));

        List<QuestionResponse> result =
                managementService.getQuestions(trainerId, assessmentId);

        assertEquals(1, result.size());
        assertEquals(questionId, result.getFirst().id());

        verify(assessmentAccessService)
                .requireCourseManagementAccess(trainerId, courseId);
    }

    @Test
    void updateQuestion_shouldAuthorizeAndReturnResponse() {

        when(assessmentService.getCourseIdForQuestion(questionId))
                .thenReturn(courseId);

        when(assessmentService.updateQuestion(
                questionId,
                questionRequest.questionText(),
                5,
                1))
                .thenReturn(question);

        QuestionResponse result = managementService.updateQuestion(
                trainerId, questionId, questionRequest);

        assertEquals(questionId, result.id());

        verify(assessmentAccessService)
                .requireCourseManagementAccess(trainerId, courseId);
    }

    @Test
    void deleteQuestion_shouldAuthorizeAndDelegate() {

        when(assessmentService.getCourseIdForQuestion(questionId))
                .thenReturn(courseId);

        managementService.deleteQuestion(trainerId, questionId);

        InOrder order = inOrder(
                assessmentService, assessmentAccessService);

        order.verify(assessmentService)
                .getCourseIdForQuestion(questionId);

        order.verify(assessmentAccessService)
                .requireCourseManagementAccess(trainerId, courseId);

        order.verify(assessmentService)
                .softDeleteQuestion(questionId);
    }

    @Test
    void addOption_shouldAuthorizeAndReturnResponse() {

        when(assessmentService.getCourseIdForQuestion(questionId))
                .thenReturn(courseId);

        when(assessmentService.addQuestionOption(
                questionId, "extends", true, 1))
                .thenReturn(option);

        QuestionOptionResponse result = managementService.addOption(
                trainerId, questionId, optionRequest);

        assertEquals(optionId, result.id());
        assertEquals(questionId, result.questionId());
        assertTrue(result.correct());

        verify(assessmentAccessService)
                .requireCourseManagementAccess(trainerId, courseId);
    }

    @Test
    void getOptions_shouldReturnOptionResponses() {

        when(assessmentService.getCourseIdForQuestion(questionId))
                .thenReturn(courseId);

        when(assessmentService.getQuestionOptions(questionId))
                .thenReturn(List.of(option));

        List<QuestionOptionResponse> result =
                managementService.getOptions(trainerId, questionId);

        assertEquals(1, result.size());
        assertEquals(optionId, result.getFirst().id());

        verify(assessmentAccessService)
                .requireCourseManagementAccess(trainerId, courseId);
    }

    @Test
    void updateOption_shouldAuthorizeAndReturnResponse() {

        when(assessmentService.getCourseIdForOption(optionId))
                .thenReturn(courseId);

        when(assessmentService.updateQuestionOption(
                optionId, "extends", true, 1))
                .thenReturn(option);

        QuestionOptionResponse result = managementService.updateOption(
                trainerId, optionId, optionRequest);

        assertEquals(optionId, result.id());

        verify(assessmentAccessService)
                .requireCourseManagementAccess(trainerId, courseId);
    }

    @Test
    void deleteOption_shouldAuthorizeAndDelegate() {

        when(assessmentService.getCourseIdForOption(optionId))
                .thenReturn(courseId);

        managementService.deleteOption(trainerId, optionId);

        InOrder order = inOrder(
                assessmentService, assessmentAccessService);

        order.verify(assessmentService)
                .getCourseIdForOption(optionId);

        order.verify(assessmentAccessService)
                .requireCourseManagementAccess(trainerId, courseId);

        order.verify(assessmentService)
                .softDeleteQuestionOption(optionId);
    }

    @Test
    void addQuestion_shouldRejectUnauthorizedTrainer() {

        when(assessmentService.getAssessment(assessmentId))
                .thenReturn(assessment);

        denyAccess();

        assertThrows(
                AccessDeniedException.class,
                () -> managementService.addQuestion(
                        trainerId, assessmentId, questionRequest));

        verify(assessmentService, never())
                .addQuestion(anyLong(), anyString(), anyInt(), anyInt());
    }

    @Test
    void getQuestions_shouldRejectUnauthorizedTrainer() {

        when(assessmentService.getAssessment(assessmentId))
                .thenReturn(assessment);

        denyAccess();

        assertThrows(
                AccessDeniedException.class,
                () -> managementService.getQuestions(
                        trainerId, assessmentId));

        verify(assessmentService, never())
                .getQuestions(anyLong());
    }

    @Test
    void updateQuestion_shouldRejectUnauthorizedTrainer() {

        when(assessmentService.getCourseIdForQuestion(questionId))
                .thenReturn(courseId);

        denyAccess();

        assertThrows(
                AccessDeniedException.class,
                () -> managementService.updateQuestion(
                        trainerId, questionId, questionRequest));

        verify(assessmentService, never())
                .updateQuestion(anyLong(), anyString(), anyInt(), anyInt());
    }

    @Test
    void deleteQuestion_shouldRejectUnauthorizedTrainer() {

        when(assessmentService.getCourseIdForQuestion(questionId))
                .thenReturn(courseId);

        denyAccess();

        assertThrows(
                AccessDeniedException.class,
                () -> managementService.deleteQuestion(
                        trainerId, questionId));

        verify(assessmentService, never())
                .softDeleteQuestion(anyLong());
    }

    @Test
    void addOption_shouldRejectUnauthorizedTrainer() {

        when(assessmentService.getCourseIdForQuestion(questionId))
                .thenReturn(courseId);

        denyAccess();

        assertThrows(
                AccessDeniedException.class,
                () -> managementService.addOption(
                        trainerId, questionId, optionRequest));

        verify(assessmentService, never())
                .addQuestionOption(
                        anyLong(), anyString(), anyBoolean(), anyInt());
    }

    @Test
    void getOptions_shouldRejectUnauthorizedTrainer() {

        when(assessmentService.getCourseIdForQuestion(questionId))
                .thenReturn(courseId);

        denyAccess();

        assertThrows(
                AccessDeniedException.class,
                () -> managementService.getOptions(
                        trainerId, questionId));

        verify(assessmentService, never())
                .getQuestionOptions(anyLong());
    }

    @Test
    void updateOption_shouldRejectUnauthorizedTrainer() {

        when(assessmentService.getCourseIdForOption(optionId))
                .thenReturn(courseId);

        denyAccess();

        assertThrows(
                AccessDeniedException.class,
                () -> managementService.updateOption(
                        trainerId, optionId, optionRequest));

        verify(assessmentService, never())
                .updateQuestionOption(
                        anyLong(), anyString(), anyBoolean(), anyInt());
    }

    @Test
    void deleteOption_shouldRejectUnauthorizedTrainer() {

        when(assessmentService.getCourseIdForOption(optionId))
                .thenReturn(courseId);

        denyAccess();

        assertThrows(
                AccessDeniedException.class,
                () -> managementService.deleteOption(
                        trainerId, optionId));

        verify(assessmentService, never())
                .softDeleteQuestionOption(anyLong());
    }

    private void denyAccess() {

        doThrow(new AccessDeniedException("Access denied."))
                .when(assessmentAccessService)
                .requireCourseManagementAccess(trainerId, courseId);
    }
}
