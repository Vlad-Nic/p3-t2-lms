package com.revature.p2.team.lms.enrollment.controller;

import com.revature.p2.team.lms.common.security.CurrentUser;

import com.revature.p2.team.lms.enrollment.dto.AssessmentAttemptResponse;
import com.revature.p2.team.lms.enrollment.dto.AssessmentResponse;
import com.revature.p2.team.lms.enrollment.dto.AssessmentAttemptDetailResponse;

import com.revature.p2.team.lms.enrollment.service.AssessmentResultService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// Trainer and administrator endpoints for reviewing submitted attempts and answers.
@RestController
@RequestMapping("/api/v1")
@PreAuthorize("hasAnyRole('TRAINER', 'ADMIN')")
public class AssessmentResultController {

        private final AssessmentResultService resultService;
        private final CurrentUser currentUser;

        public AssessmentResultController(
                        AssessmentResultService resultService,
                        CurrentUser currentUser) {

                this.resultService = resultService;
                this.currentUser = currentUser;
        }

        @GetMapping("/assessments/{assessmentId}/results")
        public ResponseEntity<List<AssessmentAttemptResponse>> getAssessmentResults(
                        @PathVariable Long assessmentId) {

                List<AssessmentAttemptResponse> response = resultService.getAssessmentResults(
                                currentUser.id(),
                                assessmentId);

                return ResponseEntity.ok(response);
        }

        @GetMapping("/assessments/{assessmentId}/results/learners/{learnerId}")
        public ResponseEntity<List<AssessmentAttemptResponse>> getLearnerAssessmentResults(
                        @PathVariable Long assessmentId,
                        @PathVariable Long learnerId) {

                List<AssessmentAttemptResponse> response = resultService.getLearnerAssessmentResults(
                                currentUser.id(),
                                assessmentId,
                                learnerId);

                return ResponseEntity.ok(response);
        }

        @GetMapping("/results/{attemptId}")
        public ResponseEntity<AssessmentAttemptDetailResponse> getAttemptDetails(
                        @PathVariable Long attemptId) {

                AssessmentAttemptDetailResponse response = resultService.getAttemptDetails(
                                currentUser.id(),
                                attemptId);

                return ResponseEntity.ok(response);
        }
        @PreAuthorize("hasRole('ADMIN')")
        @GetMapping("/admin/assessments")
        public ResponseEntity<List<AssessmentResponse>> getAdminAssessments() {
                return ResponseEntity.ok(resultService.getAdminAssessments(currentUser.id()));
        }
}
