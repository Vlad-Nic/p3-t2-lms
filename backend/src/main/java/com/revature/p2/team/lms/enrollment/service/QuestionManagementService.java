
package com.revature.p2.team.lms.enrollment.service;

import com.revature.p2.team.lms.enrollment.dto.*;
import com.revature.p2.team.lms.enrollment.model.Assessment;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class QuestionManagementService {

    private final AssessmentService assessmentService;
    private final AssessmentAccessService assessmentAccessService;

    public QuestionManagementService(
            AssessmentService assessmentService,
            AssessmentAccessService assessmentAccessService) {

        this.assessmentService = assessmentService;
        this.assessmentAccessService = assessmentAccessService;
    }

    @Transactional
    public QuestionResponse addQuestion(
            Long trainerId,
            Long assessmentId,
            QuestionRequest request) {

        requireAssessmentAccess(trainerId, assessmentId);

        return QuestionResponse.from(
                assessmentService.addQuestion(
                        assessmentId,
                        request.questionText(),
                        request.points(),
                        request.displayOrder()));
    }

    @Transactional(readOnly = true)
    public List<QuestionResponse> getQuestions(
            Long trainerId,
            Long assessmentId) {

        requireAssessmentAccess(trainerId, assessmentId);

        return assessmentService.getQuestions(assessmentId)
                .stream()
                .map(QuestionResponse::from)
                .toList();
    }

    @Transactional
    public QuestionResponse updateQuestion(
            Long trainerId,
            Long questionId,
            QuestionRequest request) {

        requireQuestionAccess(trainerId, questionId);

        return QuestionResponse.from(
                assessmentService.updateQuestion(
                        questionId,
                        request.questionText(),
                        request.points(),
                        request.displayOrder()));
    }

    @Transactional
    public void deleteQuestion(
            Long trainerId,
            Long questionId) {

        requireQuestionAccess(trainerId, questionId);

        assessmentService.softDeleteQuestion(questionId);
    }

    @Transactional
    public QuestionOptionResponse addOption(
            Long trainerId,
            Long questionId,
            QuestionOptionRequest request) {

        requireQuestionAccess(trainerId, questionId);

        return QuestionOptionResponse.from(
                assessmentService.addQuestionOption(
                        questionId,
                        request.optionText(),
                        request.correct(),
                        request.displayOrder()));
    }

    @Transactional(readOnly = true)
    public List<QuestionOptionResponse> getOptions(
            Long trainerId,
            Long questionId) {

        requireQuestionAccess(trainerId, questionId);

        return assessmentService.getQuestionOptions(questionId)
                .stream()
                .map(QuestionOptionResponse::from)
                .toList();
    }

    @Transactional
    public QuestionOptionResponse updateOption(
            Long trainerId,
            Long optionId,
            QuestionOptionRequest request) {

        requireOptionAccess(trainerId, optionId);

        return QuestionOptionResponse.from(
                assessmentService.updateQuestionOption(
                        optionId,
                        request.optionText(),
                        request.correct(),
                        request.displayOrder()));
    }

    @Transactional
    public void deleteOption(
            Long trainerId,
            Long optionId) {

        requireOptionAccess(trainerId, optionId);

        assessmentService.softDeleteQuestionOption(optionId);
    }

    private void requireAssessmentAccess(
            Long trainerId,
            Long assessmentId) {

        Assessment assessment =
                assessmentService.getAssessment(assessmentId);

        assessmentAccessService.requireCourseManagementAccess(
                trainerId, assessment.getCourseId());
    }

    // Resolve the owning course from stored relationships before checking trainer permissions.
    private void requireQuestionAccess(
            Long trainerId,
            Long questionId) {

        Long courseId =
                assessmentService.getCourseIdForQuestion(questionId);

        assessmentAccessService.requireCourseManagementAccess(
                trainerId, courseId);
    }

    private void requireOptionAccess(
            Long trainerId,
            Long optionId) {

        Long courseId =
                assessmentService.getCourseIdForOption(optionId);

        assessmentAccessService.requireCourseManagementAccess(
                trainerId, courseId);
    }
}
