package com.revature.p2.team.lms.enrollment.service;

import com.revature.p2.team.lms.enrollment.dto.AssessmentSubmissionRequest;
import com.revature.p2.team.lms.enrollment.dto.AssessmentAttemptResponse;
import com.revature.p2.team.lms.enrollment.dto.AssessmentAttemptDetailResponse;
import com.revature.p2.team.lms.enrollment.dto.AttemptAnswerResponse;

import com.revature.p2.team.lms.enrollment.enums.AssessmentStatus;

import com.revature.p2.team.lms.enrollment.exception.InvalidAssessmentStateException;
import com.revature.p2.team.lms.enrollment.exception.InvalidAssessmentConfigurationException;

import com.revature.p2.team.lms.enrollment.model.Assessment;
import com.revature.p2.team.lms.enrollment.model.AssessmentAttempt;
import com.revature.p2.team.lms.enrollment.model.AttemptAnswer;
import com.revature.p2.team.lms.enrollment.model.Enrollment;

import com.revature.p2.team.lms.enrollment.repository.AssessmentAttemptRepository;
import com.revature.p2.team.lms.enrollment.repository.AttemptAnswerRepository;

import com.revature.p2.team.lms.enrollment.service.AssessmentSubmissionValidator.ValidatedAnswer;

import com.revature.p2.team.lms.enrollment.event.AssessmentCompleted;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AssessmentSubmissionService {

    private final AssessmentAccessService assessmentAccessService;
    private final AssessmentService assessmentService;
    private final EnrollmentService enrollmentService;
    private final AssessmentSubmissionValidator submissionValidator;
    private final AssessmentAttemptRepository assessmentAttemptRepository;
    private final AttemptAnswerRepository attemptAnswerRepository;
    private final ApplicationEventPublisher eventPublisher;

    public AssessmentSubmissionService(
            AssessmentAccessService assessmentAccessService,
            AssessmentService assessmentService,
            EnrollmentService enrollmentService,
            AssessmentSubmissionValidator submissionValidator,
            AssessmentAttemptRepository assessmentAttemptRepository,
            AttemptAnswerRepository attemptAnswerRepository,
            ApplicationEventPublisher eventPublisher) {

        this.assessmentAccessService = assessmentAccessService;
        this.assessmentService = assessmentService;
        this.enrollmentService = enrollmentService;
        this.submissionValidator = submissionValidator;
        this.assessmentAttemptRepository = assessmentAttemptRepository;
        this.attemptAnswerRepository = attemptAnswerRepository;
        this.eventPublisher = eventPublisher;
    }

    // Save the scored attempt and its per-question answers in a single transaction.
    @Transactional
    public AssessmentAttemptDetailResponse submitAssessment(
            Long learnerId,
            Long assessmentId,
            AssessmentSubmissionRequest request) {

        assessmentAccessService.requireActiveLearner(learnerId);

        Assessment assessment =
                assessmentService.getAssessment(assessmentId);

        Enrollment enrollment =
                enrollmentService.requireActiveEnrollment(
                        learnerId,
                        assessment.getCourseId());

        requirePublishedAssessment(assessment);

        List<ValidatedAnswer> validatedAnswers =
                submissionValidator.validate(
                        assessmentId, request);

        int maxScore = calculateMaxScore(validatedAnswers);

        int score = calculateScore(validatedAnswers);

        AssessmentAttempt attempt = new AssessmentAttempt(
                assessment,
                enrollment,
                score,
                maxScore);

        AssessmentAttempt savedAttempt =
                assessmentAttemptRepository.save(attempt);

        List<AttemptAnswer> answers =
                createAttemptAnswers(
                        savedAttempt,
                        validatedAnswers);

        List<AttemptAnswer> savedAnswers =
                attemptAnswerRepository.saveAll(answers);

        // Synchronous listeners participate in this transaction; no notification survives a rollback.
        eventPublisher.publishEvent(new AssessmentCompleted(
                learnerId, assessment.getCourseId(), assessmentId, savedAttempt.getId(),
                assessment.getTitle(), savedAttempt.getScore(), savedAttempt.getMaxScore(), savedAttempt.isPassed()));

        return new AssessmentAttemptDetailResponse(
                AssessmentAttemptResponse.from(savedAttempt),
                savedAnswers.stream()
                        .map(AttemptAnswerResponse::from)
                        .toList());
    }

    private void requirePublishedAssessment(
            Assessment assessment) {

        if (assessment.getStatus()
                != AssessmentStatus.PUBLISHED) {

            throw new InvalidAssessmentStateException(
                    "Only published assessments can be submitted.");
        }
    }

    private int calculateMaxScore(
            List<ValidatedAnswer> validatedAnswers) {

        // Use a long to detect totals that exceed the stored integer score range.
        long maxScore = validatedAnswers.stream()
                .mapToLong(answer ->
                        answer.question().getPoints())
                .sum();

        if (maxScore <= 0
                || maxScore > Integer.MAX_VALUE) {

            throw new InvalidAssessmentConfigurationException(
                    "Assessment maximum score is invalid.");
        }

        return (int) maxScore;
    }

    private int calculateScore(
            List<ValidatedAnswer> validatedAnswers) {

        // A correct selection earns the full point value. Incorrect selections earn zero.
        return validatedAnswers.stream()
                .filter(answer ->
                        answer.selectedOption().isCorrect())
                .mapToInt(answer ->
                        answer.question().getPoints())
                .sum();
    }

    private List<AttemptAnswer> createAttemptAnswers(
            AssessmentAttempt attempt,
            List<ValidatedAnswer> validatedAnswers) {

        return validatedAnswers.stream()
                .map(answer ->
                        new AttemptAnswer(
                                attempt,
                                answer.question(),
                                answer.selectedOption()))
                .toList();
    }
}
