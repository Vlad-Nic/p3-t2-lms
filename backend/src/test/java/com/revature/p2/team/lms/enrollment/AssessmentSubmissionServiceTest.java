package com.revature.p2.team.lms.enrollment;

import com.revature.p2.team.lms.enrollment.dto.AnswerSubmissionRequest;
import com.revature.p2.team.lms.enrollment.dto.AssessmentSubmissionRequest;
import com.revature.p2.team.lms.enrollment.dto.AssessmentAttemptDetailResponse;
import com.revature.p2.team.lms.enrollment.enums.AssessmentStatus;
import com.revature.p2.team.lms.enrollment.exception.AssessmentNotFoundException;
import com.revature.p2.team.lms.enrollment.exception.InvalidAssessmentStateException;
import com.revature.p2.team.lms.enrollment.exception.InvalidAssessmentInputException;
import com.revature.p2.team.lms.enrollment.exception.InvalidAssessmentConfigurationException;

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
import com.revature.p2.team.lms.enrollment.service.AssessmentSubmissionService;
import com.revature.p2.team.lms.enrollment.service.AssessmentSubmissionValidator;
import com.revature.p2.team.lms.enrollment.service.AssessmentSubmissionValidator.ValidatedAnswer;
import com.revature.p2.team.lms.enrollment.service.EnrollmentService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.InOrder;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AssessmentSubmissionServiceTest {

    @Mock
    private AssessmentAccessService assessmentAccessService;

    @Mock
    private AssessmentService assessmentService;

    @Mock
    private EnrollmentService enrollmentService;

    @Mock
    private AssessmentSubmissionValidator submissionValidator;

    @Mock
    private AssessmentAttemptRepository assessmentAttemptRepository;

    @Mock
    private AttemptAnswerRepository attemptAnswerRepository;

    @Mock
    private org.springframework.context.ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private AssessmentSubmissionService submissionService;

    private final Long learnerId = 10L;
    private final Long courseId = 100L;
    private final Long assessmentId = 1L;
    private final Long enrollmentId = 2L;

    private Assessment assessment;
    private Enrollment enrollment;

    private Question firstQuestion;
    private Question secondQuestion;

    private QuestionOption firstCorrectOption;
    private QuestionOption firstIncorrectOption;
    private QuestionOption secondCorrectOption;
    private QuestionOption secondIncorrectOption;

    private AssessmentSubmissionRequest request;

    @BeforeEach
    void setUp() {

        assessment = new Assessment(
                courseId, "Java Fundamentals");

        assessment.setStatus(AssessmentStatus.PUBLISHED);
        assessment.setPassingPercentage(70);

        enrollment = new Enrollment(learnerId, courseId);

        firstQuestion = new Question(
                assessment,
                "Which keyword is used for inheritance?",
                1);

        firstQuestion.setPoints(7);

        secondQuestion = new Question(
                assessment,
                "Which keyword prevents method overriding?",
                2);

        secondQuestion.setPoints(3);

        firstCorrectOption = new QuestionOption(
                firstQuestion, "extends", true, 1);

        firstIncorrectOption = new QuestionOption(
                firstQuestion, "import", false, 2);

        secondCorrectOption = new QuestionOption(
                secondQuestion, "final", true, 1);

        secondIncorrectOption = new QuestionOption(
                secondQuestion, "static", false, 2);

        ReflectionTestUtils.setField(
                assessment, "id", assessmentId);

        ReflectionTestUtils.setField(
                enrollment, "id", enrollmentId);

        ReflectionTestUtils.setField(
                firstQuestion, "id", 10L);

        ReflectionTestUtils.setField(
                secondQuestion, "id", 20L);

        ReflectionTestUtils.setField(
                firstCorrectOption, "id", 101L);

        ReflectionTestUtils.setField(
                firstIncorrectOption, "id", 102L);

        ReflectionTestUtils.setField(
                secondCorrectOption, "id", 201L);

        ReflectionTestUtils.setField(
                secondIncorrectOption, "id", 202L);

        request = new AssessmentSubmissionRequest(
                List.of(
                        new AnswerSubmissionRequest(10L, 101L),
                        new AnswerSubmissionRequest(20L, 201L)));
    }

    @Test
    void submitAssessment_shouldAwardFullScore() {

        prepareSubmission(
                firstCorrectOption, secondCorrectOption);

        mockPersistence();

        AssessmentAttemptDetailResponse result =
                submit();

        assertEquals(10, result.attempt().score());
        assertEquals(10, result.attempt().maxScore());
        assertEquals(100.0, result.attempt().percentage());
        assertTrue(result.attempt().passed());
    }

    @Test
    void submitAssessment_shouldAwardPartialScore() {

        prepareSubmission(
                firstCorrectOption, secondIncorrectOption);

        mockPersistence();

        AssessmentAttemptDetailResponse result =
                submit();

        assertEquals(7, result.attempt().score());
        assertEquals(10, result.attempt().maxScore());
        assertEquals(70.0, result.attempt().percentage());
    }

    @Test
    void submitAssessment_shouldAwardZeroForAllIncorrectAnswers() {

        prepareSubmission(
                firstIncorrectOption, secondIncorrectOption);

        mockPersistence();

        AssessmentAttemptDetailResponse result =
                submit();

        assertEquals(0, result.attempt().score());
        assertEquals(10, result.attempt().maxScore());
        assertEquals(0.0, result.attempt().percentage());
        assertFalse(result.attempt().passed());
    }

    @Test
    void submitAssessment_shouldPassAtExactThreshold() {

        prepareSubmission(
                firstCorrectOption, secondIncorrectOption);

        mockPersistence();

        AssessmentAttemptDetailResponse result =
                submit();

        assertTrue(result.attempt().passed());
        assertEquals(70.0, result.attempt().percentage());
    }

    @Test
    void submitAssessment_shouldFailBelowThreshold() {

        prepareSubmission(
                firstIncorrectOption, secondCorrectOption);

        mockPersistence();

        AssessmentAttemptDetailResponse result =
                submit();

        assertEquals(3, result.attempt().score());
        assertEquals(30.0, result.attempt().percentage());
        assertFalse(result.attempt().passed());
    }

    @Test
    void submitAssessment_shouldPersistAttemptWithCorrectRelationships() {

        prepareSubmission(
                firstCorrectOption, secondCorrectOption);

        mockPersistence();

        submit();

        ArgumentCaptor<AssessmentAttempt> captor =
                ArgumentCaptor.forClass(AssessmentAttempt.class);

        verify(assessmentAttemptRepository)
                .save(captor.capture());

        AssessmentAttempt savedAttempt = captor.getValue();

        assertSame(assessment, savedAttempt.getAssessment());
        assertSame(enrollment, savedAttempt.getEnrollment());
        assertEquals(10, savedAttempt.getScore());
        assertEquals(10, savedAttempt.getMaxScore());
        assertTrue(savedAttempt.isPassed());
    }

    @Test
    void submitAssessment_shouldPersistIndividualAnswers() {

        prepareSubmission(
                firstCorrectOption, secondIncorrectOption);

        mockPersistence();

        submit();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<AttemptAnswer>> captor =
                ArgumentCaptor.forClass(List.class);

        verify(attemptAnswerRepository)
                .saveAll(captor.capture());

        List<AttemptAnswer> answers = captor.getValue();

        assertEquals(2, answers.size());

        AttemptAnswer firstAnswer = answers.getFirst();
        AttemptAnswer secondAnswer = answers.getLast();

        assertSame(firstQuestion, firstAnswer.getQuestion());

        assertSame(
                firstCorrectOption,
                firstAnswer.getSelectedOption());

        assertEquals(7, firstAnswer.getAwardedPoints());

        assertSame(secondQuestion, secondAnswer.getQuestion());

        assertSame(
                secondIncorrectOption,
                secondAnswer.getSelectedOption());

        assertEquals(0, secondAnswer.getAwardedPoints());

        assertSame(
                firstAnswer.getAttempt(),
                secondAnswer.getAttempt());
    }

    @Test
    void submitAssessment_shouldReturnPersistedIdentifiers() {

        prepareSubmission(
                firstCorrectOption, secondCorrectOption);

        mockPersistence();

        AssessmentAttemptDetailResponse result =
                submit();

        assertEquals(50L, result.attempt().id());
        assertEquals(assessmentId, result.attempt().assessmentId());
        assertEquals(enrollmentId, result.attempt().enrollmentId());
        assertEquals(learnerId, result.attempt().learnerId());

        assertEquals(2, result.answers().size());

        assertEquals(60L, result.answers().getFirst().id());
        assertEquals(61L, result.answers().getLast().id());

        assertNotNull(result.attempt().submittedAt());
    }

    @Test
    void submitAssessment_shouldReturnGradedAnswers() {

        prepareSubmission(
                firstCorrectOption, secondIncorrectOption);

        mockPersistence();

        AssessmentAttemptDetailResponse result =
                submit();

        assertEquals(
                10L, result.answers().getFirst().questionId());

        assertEquals(
                101L, result.answers().getFirst().selectedOptionId());

        assertEquals(
                7, result.answers().getFirst().awardedPoints());

        assertEquals(
                20L, result.answers().getLast().questionId());

        assertEquals(
                202L, result.answers().getLast().selectedOptionId());

        assertEquals(
                0, result.answers().getLast().awardedPoints());
    }

    @Test
    void submitAssessment_shouldValidateBeforePersistence() {

        prepareSubmission(
                firstCorrectOption, secondCorrectOption);

        mockPersistence();

        submit();

        InOrder order = inOrder(
                assessmentAccessService,
                assessmentService,
                enrollmentService,
                submissionValidator,
                assessmentAttemptRepository,
                attemptAnswerRepository);

        order.verify(assessmentAccessService)
                .requireActiveLearner(learnerId);

        order.verify(assessmentService)
                .getAssessment(assessmentId);

        order.verify(enrollmentService)
                .requireActiveEnrollment(learnerId, courseId);

        order.verify(submissionValidator)
                .validate(assessmentId, request);

        order.verify(assessmentAttemptRepository)
                .save(any(AssessmentAttempt.class));

        order.verify(attemptAnswerRepository)
                .saveAll(anyList());
    }

    @Test
    void submitAssessment_shouldRejectInactiveLearner() {

        doThrow(new AccessDeniedException(
                "An active learner account is required."))
                .when(assessmentAccessService)
                .requireActiveLearner(learnerId);

        assertThrows(
                AccessDeniedException.class,
                this::submit);

        verifyNoInteractions(
                assessmentService,
                enrollmentService,
                submissionValidator,
                assessmentAttemptRepository,
                attemptAnswerRepository);
    }

    @Test
    void submitAssessment_shouldRejectMissingAssessment() {

        when(assessmentService.getAssessment(assessmentId))
                .thenThrow(new AssessmentNotFoundException(
                        "Assessment not found."));

        assertThrows(
                AssessmentNotFoundException.class,
                this::submit);

        verifyNoInteractions(
                enrollmentService,
                submissionValidator,
                assessmentAttemptRepository,
                attemptAnswerRepository);
    }

    @Test
    void submitAssessment_shouldRejectUnenrolledLearner() {

        mockAssessment();

        when(enrollmentService.requireActiveEnrollment(
                learnerId, courseId))
                .thenThrow(new AccessDeniedException(
                        "An active course enrollment is required."));

        assertThrows(
                AccessDeniedException.class,
                this::submit);

        verifyNoInteractions(
                submissionValidator,
                assessmentAttemptRepository,
                attemptAnswerRepository);
    }

    @Test
    void submitAssessment_shouldRejectDraftAssessment() {

        assessment.setStatus(AssessmentStatus.DRAFT);

        mockAssessment();
        mockEnrollment();

        assertThrows(
                InvalidAssessmentStateException.class,
                this::submit);

        verifyNoInteractions(
                submissionValidator,
                assessmentAttemptRepository,
                attemptAnswerRepository);
    }

    @Test
    void submitAssessment_shouldRejectClosedAssessment() {

        assessment.setStatus(AssessmentStatus.CLOSED);

        mockAssessment();
        mockEnrollment();

        assertThrows(
                InvalidAssessmentStateException.class,
                this::submit);

        verifyNoInteractions(
                submissionValidator,
                assessmentAttemptRepository,
                attemptAnswerRepository);
    }

    @Test
    void submitAssessment_shouldRejectInvalidAnswers() {

        mockAssessment();
        mockEnrollment();

        when(submissionValidator.validate(
                assessmentId, request))
                .thenThrow(new InvalidAssessmentInputException(
                        "Invalid submitted answers."));

        assertThrows(
                InvalidAssessmentInputException.class,
                this::submit);

        verifyNoInteractions(
                assessmentAttemptRepository,
                attemptAnswerRepository);
    }

    @Test
    void submitAssessment_shouldRejectEmptyValidatedAnswers() {

        mockAssessment();
        mockEnrollment();

        when(submissionValidator.validate(
                assessmentId, request))
                .thenReturn(List.of());

        assertThrows(
                InvalidAssessmentConfigurationException.class,
                this::submit);

        verifyNoInteractions(
                assessmentAttemptRepository,
                attemptAnswerRepository);
    }

    @Test
    void submitAssessment_shouldRejectMaximumScoreOverflow() {

        firstQuestion.setPoints(Integer.MAX_VALUE);
        secondQuestion.setPoints(1);

        prepareSubmission(
                firstCorrectOption, secondCorrectOption);

        assertThrows(
                InvalidAssessmentConfigurationException.class,
                this::submit);

        verifyNoInteractions(
                assessmentAttemptRepository,
                attemptAnswerRepository);
    }

    @Test
    void submitAssessment_shouldAllowMultipleAttempts() {

        prepareSubmission(
                firstCorrectOption, secondCorrectOption);

        mockPersistence();

        submit();
        submit();

        ArgumentCaptor<AssessmentAttempt> captor =
                ArgumentCaptor.forClass(AssessmentAttempt.class);

        verify(assessmentAttemptRepository, times(2))
                .save(captor.capture());

        List<AssessmentAttempt> attempts =
                captor.getAllValues();

        assertNotSame(
                attempts.getFirst(),
                attempts.getLast());

        verify(attemptAnswerRepository, times(2))
                .saveAll(anyList());
    }

    @Test
    void submitAssessment_shouldNotSaveAnswersWhenAttemptSaveFails() {

        prepareSubmission(
                firstCorrectOption, secondCorrectOption);

        when(assessmentAttemptRepository.save(
                any(AssessmentAttempt.class)))
                .thenThrow(new DataIntegrityViolationException(
                        "Attempt persistence failed."));

        assertThrows(
                DataIntegrityViolationException.class,
                this::submit);

        verifyNoInteractions(attemptAnswerRepository);
    }

    @Test
    void submitAssessment_shouldPropagateAnswerPersistenceFailure() {

        prepareSubmission(
                firstCorrectOption, secondCorrectOption);

        mockAttemptPersistence();

        when(attemptAnswerRepository.saveAll(anyList()))
                .thenThrow(new DataIntegrityViolationException(
                        "Answer persistence failed."));

        assertThrows(
                DataIntegrityViolationException.class,
                this::submit);

        verify(assessmentAttemptRepository)
                .save(any(AssessmentAttempt.class));
    }

    private AssessmentAttemptDetailResponse submit() {

        return submissionService.submitAssessment(
                learnerId, assessmentId, request);
    }

    private void mockAssessment() {

        when(assessmentService.getAssessment(assessmentId))
                .thenReturn(assessment);
    }

    private void mockEnrollment() {

        when(enrollmentService.requireActiveEnrollment(
                learnerId, courseId))
                .thenReturn(enrollment);
    }

    private void prepareSubmission(
            QuestionOption firstOption,
            QuestionOption secondOption) {

        request = new AssessmentSubmissionRequest(
                List.of(
                        new AnswerSubmissionRequest(
                                firstQuestion.getId(),
                                firstOption.getId()),
                        new AnswerSubmissionRequest(
                                secondQuestion.getId(),
                                secondOption.getId())));

        mockAssessment();
        mockEnrollment();

        when(submissionValidator.validate(
                assessmentId, request))
                .thenReturn(List.of(
                        new ValidatedAnswer(
                                firstQuestion, firstOption),
                        new ValidatedAnswer(
                                secondQuestion, secondOption)));
    }

    private void mockAttemptPersistence() {

        when(assessmentAttemptRepository.save(
                any(AssessmentAttempt.class)))
                .thenAnswer(invocation -> {

                    AssessmentAttempt attempt =
                            invocation.getArgument(0);

                    ReflectionTestUtils.setField(
                            attempt, "id", 50L);

                    return attempt;
                });
    }

    private void mockPersistence() {

        mockAttemptPersistence();

        when(attemptAnswerRepository.saveAll(anyList()))
                .thenAnswer(invocation -> {

                    List<AttemptAnswer> answers =
                            invocation.getArgument(0);

                    long nextId = 60L;

                    for (AttemptAnswer answer : answers) {

                        ReflectionTestUtils.setField(
                                answer, "id", nextId++);
                    }

                    return answers;
                });
    }
    @Test
    void publishesRecordedOutcomeAfterBothAttemptAndAnswersAreSaved() {
        prepareSubmission(firstCorrectOption, secondIncorrectOption);
        mockPersistence();
        submit();
        var event = new com.revature.p2.team.lms.enrollment.event.AssessmentCompleted(
                learnerId, courseId, assessmentId, 50L, "Java Fundamentals", 7, 10, true);
        InOrder ordered = inOrder(assessmentAttemptRepository, attemptAnswerRepository, eventPublisher);
        ordered.verify(assessmentAttemptRepository).save(any(AssessmentAttempt.class));
        ordered.verify(attemptAnswerRepository).saveAll(anyList());
        ordered.verify(eventPublisher).publishEvent(event);
    }

    @Test
    void answerSaveFailureDoesNotPublishOutcome() {
        prepareSubmission(firstCorrectOption, secondIncorrectOption);
        mockAttemptPersistence();
        when(attemptAnswerRepository.saveAll(anyList())).thenThrow(new DataIntegrityViolationException("failed"));
        assertThrows(DataIntegrityViolationException.class, this::submit);
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void publishesFailedAttemptWithItsRecordedScore() {
        prepareSubmission(firstIncorrectOption, secondIncorrectOption);
        mockPersistence();
        submit();
        verify(eventPublisher).publishEvent(new com.revature.p2.team.lms.enrollment.event.AssessmentCompleted(
                learnerId, courseId, assessmentId, 50L, "Java Fundamentals", 0, 10, false));
    }
}
