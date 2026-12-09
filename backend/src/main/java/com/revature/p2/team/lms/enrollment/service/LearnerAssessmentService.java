
package com.revature.p2.team.lms.enrollment.service;

import com.revature.p2.team.lms.enrollment.dto.*;
import com.revature.p2.team.lms.enrollment.enums.AssessmentStatus;
import com.revature.p2.team.lms.enrollment.exception.AssessmentNotFoundException;
import com.revature.p2.team.lms.enrollment.model.Assessment;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class LearnerAssessmentService {

    private final AssessmentService assessmentService;
    private final AssessmentAccessService assessmentAccessService;

    public LearnerAssessmentService(
            AssessmentService assessmentService,
            AssessmentAccessService assessmentAccessService) {

        this.assessmentService = assessmentService;
        this.assessmentAccessService = assessmentAccessService;
    }

    @Transactional(readOnly = true)
    public List<AssessmentResponse> getPublishedAssessments(
            Long learnerId,
            Long courseId) {

        assessmentAccessService.requireLearnerCourseAccess(
                learnerId, courseId);

        return assessmentService.getPublishedAssessments(courseId)
                .stream()
                .map(AssessmentResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public LearnerAssessmentDetailResponse getAssessmentDetails(
            Long learnerId,
            Long assessmentId) {

        assessmentAccessService.requireActiveLearner(learnerId);

        Assessment assessment =
                assessmentService.getAssessment(assessmentId);

        assessmentAccessService.requireLearnerCourseAccess(
                learnerId, assessment.getCourseId());

        if (assessment.getStatus() != AssessmentStatus.PUBLISHED) {

            throw new AssessmentNotFoundException(
                    "Published assessment not found.");
        }

        // Use learner-facing responses so option correctness stays hidden before submission.
        List<LearnerQuestionResponse> questions =
                assessmentService.getQuestions(assessmentId)
                        .stream()
                        .map(question ->
                                LearnerQuestionResponse.from(
                                        question,
                                        assessmentService.getQuestionOptions(
                                                question.getId())))
                        .toList();

        return new LearnerAssessmentDetailResponse(
                AssessmentResponse.from(assessment),
                questions);
    }
}
