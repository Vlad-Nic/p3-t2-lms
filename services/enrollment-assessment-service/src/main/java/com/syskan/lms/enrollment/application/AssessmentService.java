package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.application.AssessmentDtos.*;
import com.syskan.lms.enrollment.domain.*;
import com.syskan.lms.enrollment.infrastructure.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import static com.syskan.lms.enrollment.application.AssessmentProblem.Code.*;
import static com.syskan.lms.enrollment.application.QuestionRules.require;

@Service
@Transactional
public class AssessmentService {
    private final AssessmentRepository assessments;
    private final QuestionRepository questions;
    private final QuestionRules rules;

    public AssessmentService(AssessmentRepository assessments, QuestionRepository questions, QuestionRules rules) {
        this.assessments = assessments;
        this.questions = questions;
        this.rules = rules;
    }

    // Caller authorization and course ownership checks are installed with the API in the next PR.
    public AssessmentResponse create(UUID courseId, UUID creatorId, AssessmentRequest request) {
        require(courseId != null, INVALID_INPUT, "Course ID is required");
        require(creatorId != null, INVALID_INPUT, "Creator is required");
        validate(request);
        Assessment a = new Assessment(courseId, request.title().trim(), creatorId);
        a.updateDetails(request.title().trim(), request.description(), request.passingPercentage());
        return AssessmentResponse.from(assessments.save(a));
    }

    @Transactional(readOnly = true)
    public AssessmentResponse get(UUID id) { return AssessmentResponse.from(entity(id)); }

    @Transactional(readOnly = true)
    public List<AssessmentResponse> list(UUID courseId) {
        return assessments.findByCourseIdAndActiveTrueOrderByCreatedAtDesc(courseId)
                .stream().map(AssessmentResponse::from).toList();
    }

    public AssessmentResponse update(UUID id, AssessmentRequest request) {
        Assessment a = entity(id);
        requireDraft(a);
        validate(request);
        a.updateDetails(request.title().trim(), request.description(), request.passingPercentage());
        return AssessmentResponse.from(assessments.save(a));
    }

    public void delete(UUID id) {
        Assessment a = entity(id);
        requireDraft(a);
        a.deactivate();
        assessments.save(a);
    }

    public AssessmentResponse publish(UUID id) {
        Assessment a = entity(id);
        requireDraft(a);
        rules.validatePublication(questions.findByAssessmentIdAndActiveTrueOrderByPositionAsc(id));
        a.publish();
        return AssessmentResponse.from(assessments.save(a));
    }

    public AssessmentResponse close(UUID id) {
        Assessment a = entity(id);
        require(a.getStatus() == AssessmentStatus.PUBLISHED, INVALID_STATE, "Only a published assessment may be closed");
        a.close();
        return AssessmentResponse.from(assessments.save(a));
    }

    Assessment entity(UUID id) {
        return assessments.findByIdAndActiveTrue(id)
                .orElseThrow(() -> new AssessmentProblem(NOT_FOUND, "Assessment not found"));
    }

    Assessment questionEditParent(UUID id) {
        Assessment a = assessments.findForQuestionEdit(id)
                .orElseThrow(() -> new AssessmentProblem(NOT_FOUND, "Assessment not found"));
        requireDraft(a);
        return a;
    }

    private void requireDraft(Assessment a) {
        require(a.getStatus() == AssessmentStatus.DRAFT, INVALID_STATE, "Only draft assessments may be edited");
    }

    private void validate(AssessmentRequest request) {
        require(request != null, INVALID_INPUT, "Assessment details are required");
        require(request.title() != null, INVALID_INPUT, "Title is required");
        require(!request.title().isBlank(), INVALID_INPUT, "Title is required");
        require(request.title().trim().length() <= 255, INVALID_INPUT, "Title cannot exceed 255 characters");
        require(request.passingPercentage() >= 0, INVALID_INPUT, "Pass mark must be at least 0");
        require(request.passingPercentage() <= 100, INVALID_INPUT, "Pass mark cannot exceed 100");
    }
}
