package com.revature.p2.team.lms.enrollment.service;

import com.revature.p2.team.lms.enrollment.dto.AssessmentAttemptResponse;
import com.revature.p2.team.lms.enrollment.dto.AssessmentResponse;
import com.revature.p2.team.lms.enrollment.dto.AssessmentAttemptDetailResponse;
import com.revature.p2.team.lms.enrollment.dto.AttemptAnswerResponse;

import com.revature.p2.team.lms.enrollment.exception.AssessmentAttemptNotFoundException;

import com.revature.p2.team.lms.enrollment.model.Assessment;
import com.revature.p2.team.lms.enrollment.model.AssessmentAttempt;

import com.revature.p2.team.lms.enrollment.repository.AssessmentAttemptRepository;
import com.revature.p2.team.lms.enrollment.repository.AttemptAnswerRepository;

import com.revature.p2.team.lms.identity.service.IdentityService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

@Service
public class AssessmentResultService {

    private final AssessmentAccessService assessmentAccessService;
    private final AssessmentService assessmentService;
    private final IdentityService identityService;

    private final AssessmentAttemptRepository
            assessmentAttemptRepository;

    private final AttemptAnswerRepository
            attemptAnswerRepository;

    public AssessmentResultService(
            AssessmentAccessService assessmentAccessService,
            AssessmentService assessmentService,
            AssessmentAttemptRepository assessmentAttemptRepository,
            AttemptAnswerRepository attemptAnswerRepository,
            IdentityService identityService) {

        this.assessmentAccessService = assessmentAccessService;
        this.assessmentService = assessmentService;
        this.identityService = identityService;

        this.assessmentAttemptRepository =
                assessmentAttemptRepository;

        this.attemptAnswerRepository =
                attemptAnswerRepository;
    }

    @Transactional(readOnly = true)
    public List<AssessmentResponse> getAdminAssessments(Long adminId) {
        assessmentAccessService.requireActiveAdmin(adminId);
        return assessmentService.getResultAssessments().stream().map(AssessmentResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<AssessmentAttemptResponse> getAssessmentResults(
            Long viewerId,
            Long assessmentId) {

        requireAssessmentResultAccess(
                viewerId, assessmentId);

        Map<Long, String> learnerNames = new HashMap<>();
        return assessmentAttemptRepository
                .findByAssessment_IdAndActiveTrueOrderBySubmittedAtDescIdDesc(
                        assessmentId)
                .stream()
                .map(attempt -> namedAttempt(attempt, learnerNames))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AssessmentAttemptResponse>
            getLearnerAssessmentResults(
                    Long viewerId,
                    Long assessmentId,
                    Long learnerId) {

        requireAssessmentResultAccess(
                viewerId, assessmentId);

        Map<Long, String> learnerNames = new HashMap<>();
        return assessmentAttemptRepository
                .findByAssessment_IdAndActiveTrueOrderBySubmittedAtDescIdDesc(
                        assessmentId)
                .stream()
                .filter(attempt -> Objects.equals(
                        attempt.getEnrollment().getLearnerId(),
                        learnerId))
                .map(attempt -> namedAttempt(attempt, learnerNames))
                .toList();
    }

    @Transactional(readOnly = true)
    public AssessmentAttemptDetailResponse getAttemptDetails(
            Long viewerId,
            Long attemptId) {

        assessmentAccessService
                .requireActiveResultViewer(viewerId);

        AssessmentAttempt attempt =
                assessmentAttemptRepository
                        .findByIdAndActiveTrue(attemptId)
                        .orElseThrow(() ->
                                new AssessmentAttemptNotFoundException(
                                        "Assessment attempt not found: "
                                                + attemptId));

        // Use the course linked to the attempt's assessment to authorize access to its answers.
        assessmentAccessService.requireCourseResultAccess(
                viewerId,
                attempt.getAssessment().getCourseId());

        List<AttemptAnswerResponse> answers =
                attemptAnswerRepository
                        .findByAttempt_IdAndActiveTrueOrderByQuestion_DisplayOrderAscIdAsc(
                                attemptId)
                        .stream()
                        .map(AttemptAnswerResponse::from)
                        .toList();

        return new AssessmentAttemptDetailResponse(
                namedAttempt(attempt, new HashMap<>()),
                answers);
    }

    private AssessmentAttemptResponse namedAttempt(AssessmentAttempt attempt, Map<Long, String> learnerNames) {
        Long learnerId = attempt.getEnrollment().getLearnerId();
        String name = learnerNames.computeIfAbsent(learnerId, id -> identityService.findUserById(id)
                .map(user -> ((user.firstName() == null ? "" : user.firstName().trim()) + " "
                        + (user.lastName() == null ? "" : user.lastName().trim())).trim())
                .orElse(""));
        return AssessmentAttemptResponse.from(attempt, name.isBlank() ? null : name);
    }

    private void requireAssessmentResultAccess(
            Long viewerId,
            Long assessmentId) {

        assessmentAccessService
                .requireActiveResultViewer(viewerId);

        Assessment assessment =
                assessmentService.getAssessment(assessmentId);

        assessmentAccessService.requireCourseResultAccess(
                viewerId,
                assessment.getCourseId());
    }
}
