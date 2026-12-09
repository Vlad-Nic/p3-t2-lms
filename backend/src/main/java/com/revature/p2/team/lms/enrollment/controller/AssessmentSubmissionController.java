
package com.revature.p2.team.lms.enrollment.controller;

import com.revature.p2.team.lms.common.security.CurrentUser;

import com.revature.p2.team.lms.enrollment.dto.AssessmentSubmissionRequest;
import com.revature.p2.team.lms.enrollment.dto.AssessmentAttemptDetailResponse;

import com.revature.p2.team.lms.enrollment.service.AssessmentSubmissionService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Accepts answer selections from the authenticated learner and returns the graded attempt.
@RestController
@RequestMapping("/api/v1")
@PreAuthorize("hasRole('LEARNER')")
public class AssessmentSubmissionController {

    private final AssessmentSubmissionService submissionService;
    private final CurrentUser currentUser;

    public AssessmentSubmissionController(
            AssessmentSubmissionService submissionService,
            CurrentUser currentUser) {

        this.submissionService = submissionService;
        this.currentUser = currentUser;
    }

    @PostMapping("/assessments/{assessmentId}/attempts")
    public ResponseEntity<AssessmentAttemptDetailResponse>
            submitAssessment(
                    @PathVariable Long assessmentId,
                    @Valid @RequestBody
                    AssessmentSubmissionRequest request) {

        AssessmentAttemptDetailResponse response =
                submissionService.submitAssessment(
                        currentUser.id(),
                        assessmentId,
                        request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }
}
