package com.revature.p2.team.lms.enrollment.controller;

import com.revature.p2.team.lms.common.security.CurrentUser;

import com.revature.p2.team.lms.enrollment.dto.AssessmentAttemptResponse;
import com.revature.p2.team.lms.enrollment.dto.AssessmentAttemptDetailResponse;

import com.revature.p2.team.lms.enrollment.service.LearnerAttemptService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// Exposes submitted attempts and graded answers to the learner who owns them.
@RestController
@RequestMapping("/api/v1")
@PreAuthorize("hasRole('LEARNER')")
public class LearnerAttemptController {

    private final LearnerAttemptService learnerAttemptService;
    private final CurrentUser currentUser;

    public LearnerAttemptController(
            LearnerAttemptService learnerAttemptService,
            CurrentUser currentUser) {

        this.learnerAttemptService = learnerAttemptService;
        this.currentUser = currentUser;
    }

    @GetMapping("/attempts")
    public ResponseEntity<List<AssessmentAttemptResponse>> getLearnerAttempts() {

        List<AssessmentAttemptResponse> response = learnerAttemptService.getLearnerAttempts(
                currentUser.id());

        return ResponseEntity.ok(response);
    }

    @GetMapping("/assessments/{assessmentId}/attempts")
    public ResponseEntity<List<AssessmentAttemptResponse>> getAssessmentAttempts(
            @PathVariable Long assessmentId) {

        List<AssessmentAttemptResponse> response = learnerAttemptService.getAssessmentAttempts(
                currentUser.id(),
                assessmentId);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/attempts/{attemptId}")
    public ResponseEntity<AssessmentAttemptDetailResponse> getAttemptDetails(
            @PathVariable Long attemptId) {

        AssessmentAttemptDetailResponse response = learnerAttemptService.getAttemptDetails(
                currentUser.id(),
                attemptId);

        return ResponseEntity.ok(response);
    }
}
