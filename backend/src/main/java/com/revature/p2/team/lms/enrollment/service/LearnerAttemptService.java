
package com.revature.p2.team.lms.enrollment.service;

import com.revature.p2.team.lms.enrollment.dto.AssessmentAttemptResponse;
import com.revature.p2.team.lms.enrollment.dto.AssessmentAttemptDetailResponse;
import com.revature.p2.team.lms.enrollment.dto.AttemptAnswerResponse;

import com.revature.p2.team.lms.enrollment.exception.AssessmentAttemptNotFoundException;

import com.revature.p2.team.lms.enrollment.model.AssessmentAttempt;

import com.revature.p2.team.lms.enrollment.repository.AssessmentAttemptRepository;
import com.revature.p2.team.lms.enrollment.repository.AttemptAnswerRepository;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

@Service
public class LearnerAttemptService {

    private final AssessmentAccessService assessmentAccessService;

    private final AssessmentAttemptRepository assessmentAttemptRepository;

    private final AttemptAnswerRepository attemptAnswerRepository;

    public LearnerAttemptService(
            AssessmentAccessService assessmentAccessService,
            AssessmentAttemptRepository assessmentAttemptRepository,
            AttemptAnswerRepository attemptAnswerRepository) {

        this.assessmentAccessService = assessmentAccessService;

        this.assessmentAttemptRepository = assessmentAttemptRepository;

        this.attemptAnswerRepository = attemptAnswerRepository;
    }

    @Transactional(readOnly = true)
    public List<AssessmentAttemptResponse> getLearnerAttempts(
            Long learnerId) {

        assessmentAccessService.requireActiveLearner(learnerId);

        return assessmentAttemptRepository
                .findByEnrollment_LearnerIdAndActiveTrueOrderBySubmittedAtDescIdDesc(
                        learnerId)
                .stream()
                .map(AssessmentAttemptResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AssessmentAttemptResponse> getAssessmentAttempts(
            Long learnerId,
            Long assessmentId) {

        assessmentAccessService.requireActiveLearner(learnerId);

        return assessmentAttemptRepository
                .findByEnrollment_LearnerIdAndActiveTrueOrderBySubmittedAtDescIdDesc(
                        learnerId)
                .stream()
                .filter(attempt -> Objects.equals(
                        attempt.getAssessment().getId(),
                        assessmentId))
                .map(AssessmentAttemptResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public AssessmentAttemptDetailResponse getAttemptDetails(
            Long learnerId,
            Long attemptId) {

        assessmentAccessService.requireActiveLearner(learnerId);

        AssessmentAttempt attempt = requireOwnedAttempt(learnerId, attemptId);

        List<AttemptAnswerResponse> answers = attemptAnswerRepository
                .findByAttempt_IdAndActiveTrueOrderByQuestion_DisplayOrderAscIdAsc(
                        attemptId)
                .stream()
                .map(AttemptAnswerResponse::from)
                .toList();

        return new AssessmentAttemptDetailResponse(
                AssessmentAttemptResponse.from(attempt),
                answers);
    }

    private AssessmentAttempt requireOwnedAttempt(
            Long learnerId,
            Long attemptId) {

        AssessmentAttempt attempt = assessmentAttemptRepository
                .findByIdAndActiveTrue(attemptId)
                .orElseThrow(() -> new AssessmentAttemptNotFoundException(
                        "Assessment attempt not found: "
                                + attemptId));

        // Attempt ownership comes from the learner linked through the attempt's enrollment.
        if (!Objects.equals(
                attempt.getEnrollment().getLearnerId(),
                learnerId)) {

            throw new AccessDeniedException(
                    "You do not have access to this assessment attempt.");
        }

        return attempt;
    }
}
