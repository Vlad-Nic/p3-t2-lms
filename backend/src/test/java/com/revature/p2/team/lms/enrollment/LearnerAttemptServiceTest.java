
package com.revature.p2.team.lms.enrollment;

import com.revature.p2.team.lms.enrollment.dto.AssessmentAttemptResponse;
import com.revature.p2.team.lms.enrollment.dto.AssessmentAttemptDetailResponse;

import com.revature.p2.team.lms.enrollment.enums.AssessmentStatus;
import com.revature.p2.team.lms.enrollment.enums.EnrollmentStatus;

import com.revature.p2.team.lms.enrollment.exception.AssessmentAttemptNotFoundException;

import com.revature.p2.team.lms.enrollment.model.Assessment;
import com.revature.p2.team.lms.enrollment.model.AssessmentAttempt;
import com.revature.p2.team.lms.enrollment.model.AttemptAnswer;
import com.revature.p2.team.lms.enrollment.model.Enrollment;
import com.revature.p2.team.lms.enrollment.model.Question;
import com.revature.p2.team.lms.enrollment.model.QuestionOption;

import com.revature.p2.team.lms.enrollment.repository.AssessmentAttemptRepository;
import com.revature.p2.team.lms.enrollment.repository.AttemptAnswerRepository;

import com.revature.p2.team.lms.enrollment.service.AssessmentAccessService;
import com.revature.p2.team.lms.enrollment.service.LearnerAttemptService;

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
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LearnerAttemptServiceTest {

    @Mock
    private AssessmentAccessService assessmentAccessService;

    @Mock
    private AssessmentAttemptRepository assessmentAttemptRepository;

    @Mock
    private AttemptAnswerRepository attemptAnswerRepository;

    @InjectMocks
    private LearnerAttemptService learnerAttemptService;

    private final Long learnerId = 10L;
    private final Long otherLearnerId = 20L;
    private final Long courseId = 100L;
    private final Long assessmentId = 1L;
    private final Long attemptId = 50L;

    private Assessment assessment;
    private Enrollment enrollment;

    private AssessmentAttempt passingAttempt;
    private AssessmentAttempt failingAttempt;

    private AttemptAnswer firstAnswer;
    private AttemptAnswer secondAnswer;

    @BeforeEach
    void setUp() {

        assessment = new Assessment(
                courseId, "Java Fundamentals");

        assessment.setStatus(AssessmentStatus.PUBLISHED);
        assessment.setPassingPercentage(70);

        enrollment = new Enrollment(learnerId, courseId);

        ReflectionTestUtils.setField(
                assessment, "id", assessmentId);

        ReflectionTestUtils.setField(
                enrollment, "id", 2L);

        passingAttempt = new AssessmentAttempt(
                assessment, enrollment, 7, 10);

        failingAttempt = new AssessmentAttempt(
                assessment, enrollment, 3, 10);

        ReflectionTestUtils.setField(
                passingAttempt, "id", attemptId);

        ReflectionTestUtils.setField(
                failingAttempt, "id", 51L);

        Question firstQuestion = new Question(
                assessment,
                "Which keyword is used for inheritance?",
                1);

        firstQuestion.setPoints(7);

        Question secondQuestion = new Question(
                assessment,
                "Which keyword prevents method overriding?",
                2);

        secondQuestion.setPoints(3);

        ReflectionTestUtils.setField(
                firstQuestion, "id", 10L);

        ReflectionTestUtils.setField(
                secondQuestion, "id", 20L);

        QuestionOption correctOption = new QuestionOption(
                firstQuestion, "extends", true, 1);

        QuestionOption incorrectOption = new QuestionOption(
                secondQuestion, "static", false, 2);

        ReflectionTestUtils.setField(
                correctOption, "id", 101L);

        ReflectionTestUtils.setField(
                incorrectOption, "id", 202L);

        firstAnswer = new AttemptAnswer(
                passingAttempt,
                firstQuestion,
                correctOption);

        secondAnswer = new AttemptAnswer(
                passingAttempt,
                secondQuestion,
                incorrectOption);

        ReflectionTestUtils.setField(
                firstAnswer, "id", 60L);

        ReflectionTestUtils.setField(
                secondAnswer, "id", 61L);
    }

    @Test
    void getLearnerAttempts_shouldReturnAttemptHistory() {

        mockHistory();

        List<AssessmentAttemptResponse> result = learnerAttemptService.getLearnerAttempts(
                learnerId);

        assertEquals(2, result.size());

        assertEquals(51L, result.getFirst().id());
        assertEquals(attemptId, result.getLast().id());

        assertFalse(result.getFirst().passed());
        assertTrue(result.getLast().passed());

        verify(assessmentAttemptRepository)
                .findByEnrollment_LearnerIdAndActiveTrueOrderBySubmittedAtDescIdDesc(
                        learnerId);
    }

    @Test
    void getLearnerAttempts_shouldReturnEmptyList() {

        when(assessmentAttemptRepository
                .findByEnrollment_LearnerIdAndActiveTrueOrderBySubmittedAtDescIdDesc(
                        learnerId))
                .thenReturn(List.of());

        var result = learnerAttemptService.getLearnerAttempts(
                learnerId);

        assertTrue(result.isEmpty());
    }

    @Test
    void getLearnerAttempts_shouldValidateLearnerBeforeRetrieval() {

        mockHistory();

        learnerAttemptService.getLearnerAttempts(learnerId);

        InOrder order = inOrder(
                assessmentAccessService,
                assessmentAttemptRepository);

        order.verify(assessmentAccessService)
                .requireActiveLearner(learnerId);

        order.verify(assessmentAttemptRepository)
                .findByEnrollment_LearnerIdAndActiveTrueOrderBySubmittedAtDescIdDesc(
                        learnerId);
    }

    @Test
    void getLearnerAttempts_shouldRejectInactiveLearner() {

        denyLearnerAccess();

        assertThrows(
                AccessDeniedException.class,
                () -> learnerAttemptService
                        .getLearnerAttempts(learnerId));

        verifyNoInteractions(
                assessmentAttemptRepository,
                attemptAnswerRepository);
    }

    @Test
    void getAssessmentAttempts_shouldReturnMatchingAttempts() {

        Assessment anotherAssessment = new Assessment(courseId, "Spring Boot");

        ReflectionTestUtils.setField(
                anotherAssessment, "id", 99L);

        AssessmentAttempt unrelatedAttempt = new AssessmentAttempt(
                anotherAssessment,
                enrollment,
                10,
                10);

        when(assessmentAttemptRepository
                .findByEnrollment_LearnerIdAndActiveTrueOrderBySubmittedAtDescIdDesc(
                        learnerId))
                .thenReturn(List.of(
                        unrelatedAttempt,
                        failingAttempt,
                        passingAttempt));

        var result = learnerAttemptService.getAssessmentAttempts(
                learnerId, assessmentId);

        assertEquals(2, result.size());

        assertTrue(result.stream().allMatch(
                attempt -> assessmentId.equals(
                        attempt.assessmentId())));
    }

    @Test
    void getAssessmentAttempts_shouldReturnEmptyWhenNoMatchingAttempts() {

        mockHistory();

        var result = learnerAttemptService.getAssessmentAttempts(
                learnerId, 99L);

        assertTrue(result.isEmpty());
    }

    @Test
    void getAssessmentAttempts_shouldPreserveRepositoryOrder() {

        mockHistory();

        var result = learnerAttemptService.getAssessmentAttempts(
                learnerId, assessmentId);

        assertEquals(51L, result.getFirst().id());
        assertEquals(attemptId, result.getLast().id());
    }

    @Test
    void getAssessmentAttempts_shouldRejectInactiveLearner() {

        denyLearnerAccess();

        assertThrows(
                AccessDeniedException.class,
                () -> learnerAttemptService.getAssessmentAttempts(
                        learnerId, assessmentId));

        verifyNoInteractions(
                assessmentAttemptRepository,
                attemptAnswerRepository);
    }

    @Test
    void getAttemptDetails_shouldReturnOwnedAttempt() {

        mockAttemptDetails();

        AssessmentAttemptDetailResponse result = learnerAttemptService.getAttemptDetails(
                learnerId, attemptId);

        assertEquals(attemptId, result.attempt().id());
        assertEquals(learnerId, result.attempt().learnerId());
        assertEquals(assessmentId, result.attempt().assessmentId());

        assertEquals(7, result.attempt().score());
        assertEquals(10, result.attempt().maxScore());
        assertEquals(70.0, result.attempt().percentage());
        assertTrue(result.attempt().passed());
    }

    @Test
    void getAttemptDetails_shouldReturnGradedAnswers() {

        mockAttemptDetails();

        var result = learnerAttemptService.getAttemptDetails(
                learnerId, attemptId);

        assertEquals(2, result.answers().size());

        assertEquals(
                10L, result.answers().getFirst().questionId());

        assertEquals(
                101L, result.answers().getFirst().selectedOptionId());

        assertEquals(
                7, result.answers().getFirst().awardedPoints());

        assertEquals(
                20L, result.answers().getLast().questionId());

        assertEquals(
                0, result.answers().getLast().awardedPoints());
    }

    @Test
    void getAttemptDetails_shouldRejectMissingAttempt() {

        when(assessmentAttemptRepository
                .findByIdAndActiveTrue(attemptId))
                .thenReturn(Optional.empty());

        assertThrows(
                AssessmentAttemptNotFoundException.class,
                () -> learnerAttemptService.getAttemptDetails(
                        learnerId, attemptId));

        verifyNoInteractions(attemptAnswerRepository);
    }

    @Test
    void getAttemptDetails_shouldRejectAnotherLearnersAttempt() {

        Enrollment otherEnrollment = new Enrollment(otherLearnerId, courseId);

        AssessmentAttempt otherAttempt = new AssessmentAttempt(
                assessment,
                otherEnrollment,
                10,
                10);

        ReflectionTestUtils.setField(
                otherAttempt, "id", attemptId);

        when(assessmentAttemptRepository
                .findByIdAndActiveTrue(attemptId))
                .thenReturn(Optional.of(otherAttempt));

        assertThrows(
                AccessDeniedException.class,
                () -> learnerAttemptService.getAttemptDetails(
                        learnerId, attemptId));

        verifyNoInteractions(attemptAnswerRepository);
    }

    @Test
    void getAttemptDetails_shouldRejectInactiveLearner() {

        denyLearnerAccess();

        assertThrows(
                AccessDeniedException.class,
                () -> learnerAttemptService.getAttemptDetails(
                        learnerId, attemptId));

        verifyNoInteractions(
                assessmentAttemptRepository,
                attemptAnswerRepository);
    }

    @Test
    void getAttemptDetails_shouldAllowClosedAssessmentResults() {

        assessment.setStatus(AssessmentStatus.CLOSED);

        mockAttemptDetails();

        var result = learnerAttemptService.getAttemptDetails(
                learnerId, attemptId);

        assertEquals(attemptId, result.attempt().id());
        assertTrue(result.attempt().passed());
    }

    @Test
    void getAttemptDetails_shouldAllowCancelledEnrollmentResults() {

        enrollment.setStatus(EnrollmentStatus.CANCELLED);
        enrollment.setActive(false);

        mockAttemptDetails();

        var result = learnerAttemptService.getAttemptDetails(
                learnerId, attemptId);

        assertEquals(attemptId, result.attempt().id());
        assertEquals(learnerId, result.attempt().learnerId());
    }

    @Test
    void getAttemptDetails_shouldAuthorizeBeforeRetrievingAnswers() {

        mockAttemptDetails();

        learnerAttemptService.getAttemptDetails(
                learnerId, attemptId);

        InOrder order = inOrder(
                assessmentAccessService,
                assessmentAttemptRepository,
                attemptAnswerRepository);

        order.verify(assessmentAccessService)
                .requireActiveLearner(learnerId);

        order.verify(assessmentAttemptRepository)
                .findByIdAndActiveTrue(attemptId);

        order.verify(attemptAnswerRepository)
                .findByAttempt_IdAndActiveTrueOrderByQuestion_DisplayOrderAscIdAsc(
                        attemptId);
    }

    @Test
    void getAttemptDetails_shouldPreserveStoredHistoricalResult() {

        assessment.setPassingPercentage(100);

        mockAttemptDetails();

        var result = learnerAttemptService.getAttemptDetails(
                learnerId, attemptId);

        assertEquals(7, result.attempt().score());
        assertEquals(70.0, result.attempt().percentage());

        // Historical pass/fail must not be recalculated.
        assertTrue(result.attempt().passed());
    }

    private void mockHistory() {

        when(assessmentAttemptRepository
                .findByEnrollment_LearnerIdAndActiveTrueOrderBySubmittedAtDescIdDesc(
                        learnerId))
                .thenReturn(List.of(
                        failingAttempt,
                        passingAttempt));
    }

    private void mockAttemptDetails() {

        when(assessmentAttemptRepository
                .findByIdAndActiveTrue(attemptId))
                .thenReturn(Optional.of(passingAttempt));

        when(attemptAnswerRepository
                .findByAttempt_IdAndActiveTrueOrderByQuestion_DisplayOrderAscIdAsc(
                        attemptId))
                .thenReturn(List.of(
                        firstAnswer,
                        secondAnswer));
    }

    private void denyLearnerAccess() {

        doThrow(new AccessDeniedException(
                "An active learner account is required."))
                .when(assessmentAccessService)
                .requireActiveLearner(learnerId);
    }
}
