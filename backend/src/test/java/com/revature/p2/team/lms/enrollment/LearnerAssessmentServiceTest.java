
package com.revature.p2.team.lms.enrollment;

import com.revature.p2.team.lms.enrollment.dto.*;
import com.revature.p2.team.lms.enrollment.enums.AssessmentStatus;
import com.revature.p2.team.lms.enrollment.exception.AssessmentNotFoundException;
import com.revature.p2.team.lms.enrollment.model.*;
import com.revature.p2.team.lms.enrollment.service.AssessmentAccessService;
import com.revature.p2.team.lms.enrollment.service.AssessmentService;
import com.revature.p2.team.lms.enrollment.service.LearnerAssessmentService;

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
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LearnerAssessmentServiceTest {

    @Mock
    private AssessmentService assessmentService;

    @Mock
    private AssessmentAccessService assessmentAccessService;

    @InjectMocks
    private LearnerAssessmentService learnerAssessmentService;

    private final Long learnerId = 10L;
    private final Long courseId = 100L;
    private final Long assessmentId = 1L;
    private final Long questionId = 2L;

    private Assessment assessment;
    private Question question;
    private QuestionOption correctOption;
    private QuestionOption incorrectOption;

    @BeforeEach
    void setUp() {

        assessment = new Assessment(
                courseId, "Java Fundamentals");

        assessment.setStatus(AssessmentStatus.PUBLISHED);

        question = new Question(
                assessment,
                "Which keyword is used for inheritance?",
                1);

        question.setPoints(5);

        correctOption = new QuestionOption(
                question, "extends", true, 1);

        incorrectOption = new QuestionOption(
                question, "import", false, 2);

        ReflectionTestUtils.setField(
                assessment, "id", assessmentId);

        ReflectionTestUtils.setField(
                question, "id", questionId);

        ReflectionTestUtils.setField(
                correctOption, "id", 3L);

        ReflectionTestUtils.setField(
                incorrectOption, "id", 4L);
    }

    @Test
    void getPublishedAssessments_shouldReturnResponses() {

        when(assessmentService.getPublishedAssessments(courseId))
                .thenReturn(List.of(assessment));

        List<AssessmentResponse> result =
                learnerAssessmentService.getPublishedAssessments(
                        learnerId, courseId);

        assertEquals(1, result.size());
        assertEquals(assessmentId, result.getFirst().id());
        assertEquals(
                AssessmentStatus.PUBLISHED,
                result.getFirst().status());

        InOrder order = inOrder(
                assessmentAccessService, assessmentService);

        order.verify(assessmentAccessService)
                .requireLearnerCourseAccess(learnerId, courseId);

        order.verify(assessmentService)
                .getPublishedAssessments(courseId);
    }

    @Test
    void getPublishedAssessments_shouldReturnEmptyList() {

        when(assessmentService.getPublishedAssessments(courseId))
                .thenReturn(List.of());

        List<AssessmentResponse> result =
                learnerAssessmentService.getPublishedAssessments(
                        learnerId, courseId);

        assertTrue(result.isEmpty());
    }

    @Test
    void getPublishedAssessments_shouldRejectUnauthorizedLearner() {

        denyCourseAccess();

        assertThrows(
                AccessDeniedException.class,
                () -> learnerAssessmentService.getPublishedAssessments(
                        learnerId, courseId));

        verifyNoInteractions(assessmentService);
    }

    @Test
    void getAssessmentDetails_shouldReturnAssessmentAndQuestions() {

        mockPublishedAssessment();

        when(assessmentService.getQuestions(assessmentId))
                .thenReturn(List.of(question));

        when(assessmentService.getQuestionOptions(questionId))
                .thenReturn(List.of(correctOption, incorrectOption));

        LearnerAssessmentDetailResponse result =
                learnerAssessmentService.getAssessmentDetails(
                        learnerId, assessmentId);

        assertEquals(assessmentId, result.assessment().id());
        assertEquals(1, result.questions().size());

        LearnerQuestionResponse questionResponse =
                result.questions().getFirst();

        assertEquals(questionId, questionResponse.id());
        assertEquals(5, questionResponse.points());
        assertEquals(2, questionResponse.options().size());

        assertEquals(
                "extends",
                questionResponse.options().getFirst().optionText());

        assertEquals(
                "import",
                questionResponse.options().getLast().optionText());
    }

    @Test
    void getAssessmentDetails_shouldAuthorizeBeforeReadingQuestions() {

        mockPublishedAssessment();

        when(assessmentService.getQuestions(assessmentId))
                .thenReturn(List.of(question));

        when(assessmentService.getQuestionOptions(questionId))
                .thenReturn(List.of(correctOption, incorrectOption));

        learnerAssessmentService.getAssessmentDetails(
                learnerId, assessmentId);

        InOrder order = inOrder(
                assessmentAccessService, assessmentService);

        order.verify(assessmentAccessService)
                .requireActiveLearner(learnerId);

        order.verify(assessmentService)
                .getAssessment(assessmentId);

        order.verify(assessmentAccessService)
                .requireLearnerCourseAccess(learnerId, courseId);

        order.verify(assessmentService)
                .getQuestions(assessmentId);

        order.verify(assessmentService)
                .getQuestionOptions(questionId);
    }

    @Test
    void getAssessmentDetails_shouldNotExposeCorrectAnswerFlag() {

        mockPublishedAssessment();

        when(assessmentService.getQuestions(assessmentId))
                .thenReturn(List.of(question));

        when(assessmentService.getQuestionOptions(questionId))
                .thenReturn(List.of(correctOption, incorrectOption));

        LearnerAssessmentDetailResponse result =
                learnerAssessmentService.getAssessmentDetails(
                        learnerId, assessmentId);

        LearnerQuestionOptionResponse response =
                result.questions()
                        .getFirst()
                        .options()
                        .getFirst();

        List<String> fieldNames = Arrays.stream(
                        response.getClass().getRecordComponents())
                .map(component -> component.getName())
                .toList();

        assertEquals(
                List.of("id", "optionText", "displayOrder"),
                fieldNames);
    }

    @Test
    void getAssessmentDetails_shouldRejectMissingAssessment() {

        when(assessmentService.getAssessment(assessmentId))
                .thenThrow(new AssessmentNotFoundException(
                        "Assessment not found."));

        assertThrows(
                AssessmentNotFoundException.class,
                () -> learnerAssessmentService.getAssessmentDetails(
                        learnerId, assessmentId));

        verify(assessmentService, never())
                .getQuestions(anyLong());
    }

    @Test
    void getAssessmentDetails_shouldRejectDraftAssessment() {

        assessment.setStatus(AssessmentStatus.DRAFT);

        mockPublishedAssessment();

        assertThrows(
                AssessmentNotFoundException.class,
                () -> learnerAssessmentService.getAssessmentDetails(
                        learnerId, assessmentId));

        verify(assessmentService, never())
                .getQuestions(anyLong());
    }

    @Test
    void getAssessmentDetails_shouldRejectClosedAssessment() {

        assessment.setStatus(AssessmentStatus.CLOSED);

        mockPublishedAssessment();

        assertThrows(
                AssessmentNotFoundException.class,
                () -> learnerAssessmentService.getAssessmentDetails(
                        learnerId, assessmentId));

        verify(assessmentService, never())
                .getQuestions(anyLong());
    }

    @Test
    void getAssessmentDetails_shouldRejectUnauthorizedLearner() {

        mockPublishedAssessment();

        denyCourseAccess();

        assertThrows(
                AccessDeniedException.class,
                () -> learnerAssessmentService.getAssessmentDetails(
                        learnerId, assessmentId));

        verify(assessmentService, never())
                .getQuestions(anyLong());

        verify(assessmentService, never())
                .getQuestionOptions(anyLong());
    }

    @Test
    void getAssessmentDetails_shouldRejectInactiveLearner() {

        doThrow(new AccessDeniedException(
                "An active learner account is required."))
                .when(assessmentAccessService)
                .requireActiveLearner(learnerId);

        assertThrows(
                AccessDeniedException.class,
                () -> learnerAssessmentService.getAssessmentDetails(
                        learnerId, assessmentId));

        verifyNoInteractions(assessmentService);
    }

    @Test
    void getAssessmentDetails_shouldPreserveQuestionOrder() {

        mockPublishedAssessment();

        Question secondQuestion = new Question(
                assessment, "What is encapsulation?", 2);

        ReflectionTestUtils.setField(
                secondQuestion, "id", 5L);

        when(assessmentService.getQuestions(assessmentId))
                .thenReturn(List.of(question, secondQuestion));

        when(assessmentService.getQuestionOptions(questionId))
                .thenReturn(List.of(correctOption, incorrectOption));

        when(assessmentService.getQuestionOptions(5L))
                .thenReturn(List.of());

        LearnerAssessmentDetailResponse result =
                learnerAssessmentService.getAssessmentDetails(
                        learnerId, assessmentId);

        assertEquals(2, result.questions().size());
        assertEquals(2L, result.questions().getFirst().id());
        assertEquals(5L, result.questions().getLast().id());
    }

    private void mockPublishedAssessment() {

        when(assessmentService.getAssessment(assessmentId))
                .thenReturn(assessment);
    }

    private void denyCourseAccess() {

        doThrow(new AccessDeniedException(
                "An active course enrollment is required."))
                .when(assessmentAccessService)
                .requireLearnerCourseAccess(learnerId, courseId);
    }
}
