
package com.revature.p2.team.lms.enrollment.controller;

import com.revature.p2.team.lms.common.security.CurrentUser;
import com.revature.p2.team.lms.enrollment.dto.AssessmentResponse;
import com.revature.p2.team.lms.enrollment.dto.LearnerAssessmentDetailResponse;
import com.revature.p2.team.lms.enrollment.service.LearnerAssessmentService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// Exposes published assessments to enrolled learners without revealing correct options.
@RestController
@RequestMapping("/api/v1")
@PreAuthorize("hasRole('LEARNER')")
public class LearnerAssessmentController {

    private final LearnerAssessmentService learnerAssessmentService;
    private final CurrentUser currentUser;

    public LearnerAssessmentController(
            LearnerAssessmentService learnerAssessmentService,
            CurrentUser currentUser) {

        this.learnerAssessmentService = learnerAssessmentService;
        this.currentUser = currentUser;
    }

    @GetMapping("/courses/{courseId}/learner-assessments")
    public ResponseEntity<List<AssessmentResponse>> getPublishedAssessments(
            @PathVariable Long courseId) {

        List<AssessmentResponse> response = learnerAssessmentService.getPublishedAssessments(
                currentUser.id(),
                courseId);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/learner-assessments/{assessmentId}")
    public ResponseEntity<LearnerAssessmentDetailResponse> getAssessmentDetails(
            @PathVariable Long assessmentId) {

        LearnerAssessmentDetailResponse response = learnerAssessmentService.getAssessmentDetails(
                currentUser.id(),
                assessmentId);

        return ResponseEntity.ok(response);
    }
}
