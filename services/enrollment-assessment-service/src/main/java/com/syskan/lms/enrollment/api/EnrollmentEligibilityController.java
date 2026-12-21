package com.syskan.lms.enrollment.api;

import com.syskan.lms.enrollment.application.EnrollmentLifecycleService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
public class EnrollmentEligibilityController {
    private final EnrollmentLifecycleService lifecycle;

    public EnrollmentEligibilityController(EnrollmentLifecycleService lifecycle) {
        this.lifecycle = lifecycle;
    }

    @GetMapping("/api/v1/courses/{courseId}/enrollments/me")
    @PreAuthorize("hasRole('LEARNER')")
    public EligibilityResponse isLearnerEnrolled(@PathVariable UUID courseId, JwtAuthenticationToken auth) {
        return new EligibilityResponse(lifecycle.isLearnerEnrolled(
                UUID.fromString(auth.getToken().getSubject()), courseId));
    }

    public record EligibilityResponse(boolean enrolled) {}
}
