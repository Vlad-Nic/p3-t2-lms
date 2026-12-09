package com.revature.p2.team.lms.enrollment.controller;

import com.revature.p2.team.lms.common.security.CurrentUser;
import com.revature.p2.team.lms.enrollment.dto.EnrollmentResponse;
import com.revature.p2.team.lms.enrollment.model.Enrollment;
import com.revature.p2.team.lms.enrollment.service.EnrollmentService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// Enrollment endpoints take the learner ID from the authenticated user.
@RestController
@RequestMapping("/api/v1")
@PreAuthorize("hasRole('LEARNER')")
public class EnrollmentController {

    private final EnrollmentService enrollmentService;
    private final CurrentUser currentUser;

    public EnrollmentController(
            EnrollmentService enrollmentService,
            CurrentUser currentUser) {

        this.enrollmentService = enrollmentService;
        this.currentUser = currentUser;
    }

    @PostMapping("/courses/{courseId}/enrollments")
    public ResponseEntity<EnrollmentResponse> enroll(
            @PathVariable Long courseId) {

        Long learnerId = currentUser.id();

        Enrollment enrollment =
                enrollmentService.enroll(learnerId, courseId);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(EnrollmentResponse.from(enrollment));
    }

    @GetMapping("/enrollments")
    public ResponseEntity<List<EnrollmentResponse>>
            getLearnerEnrollments() {

        Long learnerId = currentUser.id();

        List<EnrollmentResponse> enrollments =
                enrollmentService
                        .getLearnerEnrollments(learnerId)
                        .stream()
                        .map(EnrollmentResponse::from)
                        .toList();

        return ResponseEntity.ok(enrollments);
    }

    @GetMapping("/enrollments/{enrollmentId}")
    public ResponseEntity<EnrollmentResponse> getEnrollment(
            @PathVariable Long enrollmentId) {

        Long learnerId = currentUser.id();

        Enrollment enrollment =
                enrollmentService.getEnrollment(enrollmentId, learnerId);

        return ResponseEntity.ok(
                EnrollmentResponse.from(enrollment));
    }

    // Cancellation deactivates the enrollment and preserves its history.
    @DeleteMapping("/enrollments/{enrollmentId}")
    public ResponseEntity<Void> deleteEnrollment(
            @PathVariable Long enrollmentId) {

        Long learnerId = currentUser.id();

        enrollmentService.softDeleteEnrollment(enrollmentId, learnerId);

        return ResponseEntity.noContent().build();
    }
}