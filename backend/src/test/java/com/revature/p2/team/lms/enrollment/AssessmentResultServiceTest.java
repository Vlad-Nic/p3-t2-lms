package com.revature.p2.team.lms.enrollment;

import com.revature.p2.team.lms.enrollment.dto.AssessmentAttemptResponse;
import com.revature.p2.team.lms.enrollment.dto.AssessmentAttemptDetailResponse;

import com.revature.p2.team.lms.enrollment.enums.AssessmentStatus;
import com.revature.p2.team.lms.enrollment.enums.EnrollmentStatus;

import com.revature.p2.team.lms.enrollment.exception.AssessmentNotFoundException;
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
import com.revature.p2.team.lms.enrollment.service.AssessmentService;
import com.revature.p2.team.lms.enrollment.service.AssessmentResultService;

import com.revature.p2.team.lms.identity.service.IdentityService;
import com.revature.p2.team.lms.identity.dto.UserSummary;
import java.util.Set;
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
class AssessmentResultServiceTest {

    @Mock
    private AssessmentAccessService assessmentAccessService;

    @Mock
    private AssessmentService assessmentService;

    @Mock
    private AssessmentAttemptRepository assessmentAttemptRepository;

    @Mock
    private AttemptAnswerRepository attemptAnswerRepository;

    @Mock
    private IdentityService identityService;

    @InjectMocks
    private AssessmentResultService resultService;

    private final Long trainerId = 30L;
    private final Long adminId = 40L;

    private final Long learnerId = 10L;
    private final Long otherLearnerId = 20L;

    private final Long courseId = 100L;
    private final Long assessmentId = 1L;
    private final Long attemptId = 50L;

    private Assessment assessment;
    private Enrollment enrollment;

    private AssessmentAttempt firstAttempt;
    private AssessmentAttempt secondAttempt;
    private AssessmentAttempt thirdAttempt;

    private AttemptAnswer firstAnswer;
    private AttemptAnswer secondAnswer;

    @BeforeEach
    void setUp() {

        assessment = new Assessment(
                courseId, "Java Fundamentals");

        assessment.setStatus(AssessmentStatus.PUBLISHED);
        assessment.setPassingPercentage(70);

        ReflectionTestUtils.setField(
                assessment, "id", assessmentId);

        enrollment = new Enrollment(
                learnerId, courseId);

        Enrollment otherEnrollment =
                new Enrollment(otherLearnerId, courseId);

        ReflectionTestUtils.setField(
                enrollment, "id", 2L);

        ReflectionTestUtils.setField(
                otherEnrollment, "id", 3L);

        firstAttempt = new AssessmentAttempt(
                assessment, enrollment, 7, 10);

        secondAttempt = new AssessmentAttempt(
                assessment, otherEnrollment, 10, 10);

        thirdAttempt = new AssessmentAttempt(
                assessment, enrollment, 3, 10);

        ReflectionTestUtils.setField(
                firstAttempt, "id", attemptId);

        ReflectionTestUtils.setField(
                secondAttempt, "id", 51L);

        ReflectionTestUtils.setField(
                thirdAttempt, "id", 52L);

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

        QuestionOption correctOption =
                new QuestionOption(
                        firstQuestion, "extends", true, 1);

        QuestionOption incorrectOption =
                new QuestionOption(
                        secondQuestion, "static", false, 2);

        ReflectionTestUtils.setField(
                correctOption, "id", 101L);

        ReflectionTestUtils.setField(
                incorrectOption, "id", 202L);

        firstAnswer = new AttemptAnswer(
                firstAttempt,
                firstQuestion,
                correctOption);

        secondAnswer = new AttemptAnswer(
                firstAttempt,
                secondQuestion,
                incorrectOption);

        ReflectionTestUtils.setField(
                firstAnswer, "id", 60L);

        ReflectionTestUtils.setField(
                secondAnswer, "id", 61L);
    }

    @Test
    void getAssessmentResults_shouldReturnAllAssessmentAttempts() {

        mockAssessment();
        mockResults();

        List<AssessmentAttemptResponse> results =
                resultService.getAssessmentResults(
                        trainerId, assessmentId);

        assertEquals(3, results.size());

        assertEquals(52L, results.get(0).id());
        assertEquals(51L, results.get(1).id());
        assertEquals(attemptId, results.get(2).id());

        assertEquals(
                otherLearnerId,
                results.get(1).learnerId());
    }

    @Test
    void getAssessmentResults_shouldSupportAdminAccess() {

        mockAssessment();
        mockResults();

        var results = resultService.getAssessmentResults(
                adminId, assessmentId);

        assertEquals(3, results.size());

        verify(assessmentAccessService)
                .requireActiveResultViewer(adminId);

        verify(assessmentAccessService)
                .requireCourseResultAccess(adminId, courseId);
    }

    @Test
    void getAssessmentResults_shouldReturnEmptyList() {

        mockAssessment();

        when(assessmentAttemptRepository
                .findByAssessment_IdAndActiveTrueOrderBySubmittedAtDescIdDesc(
                        assessmentId))
                .thenReturn(List.of());

        var results = resultService.getAssessmentResults(
                trainerId, assessmentId);

        assertTrue(results.isEmpty());
    }

    @Test
    void getAssessmentResults_shouldAuthorizeBeforeRetrievingResults() {

        mockAssessment();
        mockResults();

        resultService.getAssessmentResults(
                trainerId, assessmentId);

        InOrder order = inOrder(
                assessmentAccessService,
                assessmentService,
                assessmentAttemptRepository);

        order.verify(assessmentAccessService)
                .requireActiveResultViewer(trainerId);

        order.verify(assessmentService)
                .getAssessment(assessmentId);

        order.verify(assessmentAccessService)
                .requireCourseResultAccess(trainerId, courseId);

        order.verify(assessmentAttemptRepository)
                .findByAssessment_IdAndActiveTrueOrderBySubmittedAtDescIdDesc(
                        assessmentId);
    }

    @Test
    void getAssessmentResults_shouldRejectUnauthorizedViewer() {

        denyViewer(trainerId);

        assertThrows(
                AccessDeniedException.class,
                () -> resultService.getAssessmentResults(
                        trainerId, assessmentId));

        verifyNoInteractions(
                assessmentService,
                assessmentAttemptRepository,
                attemptAnswerRepository);
    }

    @Test
    void getAssessmentResults_shouldRejectUnauthorizedCourseAccess() {

        mockAssessment();
        denyCourseAccess(trainerId);

        assertThrows(
                AccessDeniedException.class,
                () -> resultService.getAssessmentResults(
                        trainerId, assessmentId));

        verifyNoInteractions(
                assessmentAttemptRepository,
                attemptAnswerRepository);
    }

    @Test
    void getAssessmentResults_shouldRejectMissingAssessment() {

        when(assessmentService.getAssessment(assessmentId))
                .thenThrow(new AssessmentNotFoundException(
                        "Assessment not found."));

        assertThrows(
                AssessmentNotFoundException.class,
                () -> resultService.getAssessmentResults(
                        trainerId, assessmentId));

        verifyNoInteractions(
                assessmentAttemptRepository,
                attemptAnswerRepository);
    }

    @Test
    void getAssessmentResults_shouldAllowClosedAssessmentResults() {

        assessment.setStatus(AssessmentStatus.CLOSED);

        mockAssessment();
        mockResults();

        var results = resultService.getAssessmentResults(
                trainerId, assessmentId);

        assertEquals(3, results.size());
    }

    @Test
    void getLearnerAssessmentResults_shouldReturnMatchingLearnerAttempts() {

        mockAssessment();
        mockResults();

        var results =
                resultService.getLearnerAssessmentResults(
                        trainerId, assessmentId, learnerId);

        assertEquals(2, results.size());

        assertEquals(52L, results.getFirst().id());
        assertEquals(attemptId, results.getLast().id());

        assertTrue(results.stream().allMatch(
                result -> learnerId.equals(result.learnerId())));
    }

    @Test
    void getLearnerAssessmentResults_shouldReturnEmptyWhenNoMatches() {

        mockAssessment();
        mockResults();

        var results =
                resultService.getLearnerAssessmentResults(
                        trainerId, assessmentId, 999L);

        assertTrue(results.isEmpty());
    }

    @Test
    void getLearnerAssessmentResults_shouldSupportAdminAccess() {

        mockAssessment();
        mockResults();

        var results =
                resultService.getLearnerAssessmentResults(
                        adminId, assessmentId, otherLearnerId);

        assertEquals(1, results.size());
        assertEquals(51L, results.getFirst().id());

        verify(assessmentAccessService)
                .requireCourseResultAccess(adminId, courseId);
    }

    @Test
    void getLearnerAssessmentResults_shouldRejectUnauthorizedCourseAccess() {

        mockAssessment();
        denyCourseAccess(trainerId);

        assertThrows(
                AccessDeniedException.class,
                () -> resultService.getLearnerAssessmentResults(
                        trainerId, assessmentId, learnerId));

        verifyNoInteractions(
                assessmentAttemptRepository,
                attemptAnswerRepository);
    }

    @Test
    void getLearnerAssessmentResults_shouldRejectUnauthorizedViewer() {

        denyViewer(trainerId);

        assertThrows(
                AccessDeniedException.class,
                () -> resultService.getLearnerAssessmentResults(
                        trainerId, assessmentId, learnerId));

        verifyNoInteractions(
                assessmentService,
                assessmentAttemptRepository,
                attemptAnswerRepository);
    }

    @Test
    void getAttemptDetails_shouldReturnAuthorizedAttempt() {

        mockAttemptDetails();

        AssessmentAttemptDetailResponse result =
                resultService.getAttemptDetails(
                        trainerId, attemptId);

        assertEquals(attemptId, result.attempt().id());
        assertEquals(learnerId, result.attempt().learnerId());
        assertEquals(7, result.attempt().score());
        assertEquals(10, result.attempt().maxScore());
        assertTrue(result.attempt().passed());
    }

    @Test
    void getAttemptDetails_shouldReturnGradedAnswers() {

        mockAttemptDetails();

        var result = resultService.getAttemptDetails(
                trainerId, attemptId);

        assertEquals(2, result.answers().size());

        assertEquals(
                10L, result.answers().getFirst().questionId());

        assertEquals(
                101L, result.answers().getFirst().selectedOptionId());

        assertEquals(
                7, result.answers().getFirst().awardedPoints());

        assertEquals(
                0, result.answers().getLast().awardedPoints());
    }

    @Test
    void getAttemptDetails_shouldSupportAdminAccess() {

        mockAttemptDetails();

        var result = resultService.getAttemptDetails(
                adminId, attemptId);

        assertEquals(attemptId, result.attempt().id());

        verify(assessmentAccessService)
                .requireCourseResultAccess(adminId, courseId);
    }

    @Test
    void getAttemptDetails_shouldRejectMissingAttempt() {

        when(assessmentAttemptRepository
                .findByIdAndActiveTrue(attemptId))
                .thenReturn(Optional.empty());

        assertThrows(
                AssessmentAttemptNotFoundException.class,
                () -> resultService.getAttemptDetails(
                        trainerId, attemptId));

        verifyNoInteractions(attemptAnswerRepository);
    }

    @Test
    void getAttemptDetails_shouldRejectUnauthorizedCourseAccess() {

        when(assessmentAttemptRepository
                .findByIdAndActiveTrue(attemptId))
                .thenReturn(Optional.of(firstAttempt));

        denyCourseAccess(trainerId);

        assertThrows(
                AccessDeniedException.class,
                () -> resultService.getAttemptDetails(
                        trainerId, attemptId));

        verifyNoInteractions(attemptAnswerRepository);
    }

    @Test
    void getAttemptDetails_shouldRejectUnauthorizedViewer() {

        denyViewer(trainerId);

        assertThrows(
                AccessDeniedException.class,
                () -> resultService.getAttemptDetails(
                        trainerId, attemptId));

        verifyNoInteractions(
                assessmentAttemptRepository,
                attemptAnswerRepository);
    }

    @Test
    void getAttemptDetails_shouldAuthorizeBeforeRetrievingAnswers() {

        mockAttemptDetails();

        resultService.getAttemptDetails(
                trainerId, attemptId);

        InOrder order = inOrder(
                assessmentAccessService,
                assessmentAttemptRepository,
                attemptAnswerRepository);

        order.verify(assessmentAccessService)
                .requireActiveResultViewer(trainerId);

        order.verify(assessmentAttemptRepository)
                .findByIdAndActiveTrue(attemptId);

        order.verify(assessmentAccessService)
                .requireCourseResultAccess(trainerId, courseId);

        order.verify(attemptAnswerRepository)
                .findByAttempt_IdAndActiveTrueOrderByQuestion_DisplayOrderAscIdAsc(
                        attemptId);
    }

    @Test
    void getAttemptDetails_shouldPreserveCancelledEnrollmentResults() {

        enrollment.setStatus(EnrollmentStatus.CANCELLED);
        enrollment.setActive(false);

        mockAttemptDetails();

        var result = resultService.getAttemptDetails(
                trainerId, attemptId);

        assertEquals(attemptId, result.attempt().id());
        assertEquals(learnerId, result.attempt().learnerId());
    }

    @Test
    void getAttemptDetails_shouldPreserveHistoricalPassStatus() {

        assessment.setStatus(AssessmentStatus.CLOSED);
        assessment.setPassingPercentage(100);

        mockAttemptDetails();

        var result = resultService.getAttemptDetails(
                trainerId, attemptId);

        assertEquals(70.0, result.attempt().percentage());
        assertTrue(result.attempt().passed());
    }

    @Test
    void getAssessmentResults_shouldResolveNamesOncePerLearner() {
        mockAssessment();
        mockResults();
        when(identityService.findUserById(learnerId)).thenReturn(Optional.of(
                new UserSummary(learnerId, "demo@example.test", "Alex", "Morgan", Set.of(), true)));
        var results = resultService.getAssessmentResults(trainerId, assessmentId);
        assertEquals("Alex Morgan", results.get(0).learnerName());
        assertNull(results.get(1).learnerName());
        assertEquals("Alex Morgan", results.get(2).learnerName());
        verify(identityService, times(1)).findUserById(learnerId);
        verify(identityService, times(1)).findUserById(otherLearnerId);
    }

    @Test
    void getAttemptDetails_shouldResolveLearnerName() {
        mockAttemptDetails();
        when(identityService.findUserById(learnerId)).thenReturn(Optional.of(
                new UserSummary(learnerId, "demo@example.test", "Alex", "Morgan", Set.of(), false)));
        assertEquals("Alex Morgan", resultService.getAttemptDetails(trainerId, attemptId).attempt().learnerName());
    }

    private void mockAssessment() {

        when(assessmentService.getAssessment(assessmentId))
                .thenReturn(assessment);
    }

    private void mockResults() {

        when(assessmentAttemptRepository
                .findByAssessment_IdAndActiveTrueOrderBySubmittedAtDescIdDesc(
                        assessmentId))
                .thenReturn(List.of(
                        thirdAttempt,
                        secondAttempt,
                        firstAttempt));
    }

    private void mockAttemptDetails() {

        when(assessmentAttemptRepository
                .findByIdAndActiveTrue(attemptId))
                .thenReturn(Optional.of(firstAttempt));

        when(attemptAnswerRepository
                .findByAttempt_IdAndActiveTrueOrderByQuestion_DisplayOrderAscIdAsc(
                        attemptId))
                .thenReturn(List.of(
                        firstAnswer,
                        secondAnswer));
    }

    private void denyViewer(Long viewerId) {

        doThrow(new AccessDeniedException(
                "An active trainer or administrator account is required."))
                .when(assessmentAccessService)
                .requireActiveResultViewer(viewerId);
    }

    private void denyCourseAccess(Long viewerId) {

        doThrow(new AccessDeniedException(
                "Course result access denied."))
                .when(assessmentAccessService)
                .requireCourseResultAccess(viewerId, courseId);
    }
    @Test
    void adminDiscoveryRequiresActiveAdministratorAndReturnsAssessmentMetadata() {
        when(assessmentService.getResultAssessments()).thenReturn(List.of(assessment));
        var result = resultService.getAdminAssessments(adminId);
        assertEquals(1, result.size());
        assertEquals(assessmentId, result.getFirst().id());
        assertEquals(courseId, result.getFirst().courseId());
        verify(assessmentAccessService).requireActiveAdmin(adminId);
    }

    @Test
    void nonAdminCannotDiscoverAllAssessments() {
        doThrow(new AccessDeniedException("Admin required")).when(assessmentAccessService).requireActiveAdmin(trainerId);
        assertThrows(AccessDeniedException.class, () -> resultService.getAdminAssessments(trainerId));
        verifyNoInteractions(assessmentService);
    }
}
