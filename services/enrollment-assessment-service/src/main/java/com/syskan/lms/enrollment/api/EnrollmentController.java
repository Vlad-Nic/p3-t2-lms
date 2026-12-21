package com.syskan.lms.enrollment.api;

import com.syskan.lms.enrollment.application.EnrollmentResponse;
import com.syskan.lms.enrollment.application.EnrollmentSagaService;
import com.syskan.lms.enrollment.common.ApiException;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class EnrollmentController {
    private final EnrollmentSagaService enrollments;
    private final boolean requestsEnabled;

    public EnrollmentController(EnrollmentSagaService enrollments,
            @Value("${lms.enrollment.requests-enabled:false}") boolean requestsEnabled) {
        this.enrollments = enrollments;
        this.requestsEnabled = requestsEnabled;
    }

    @PostMapping("/courses/{courseId}/enrollments")
    @PreAuthorize("hasRole('LEARNER')")
    public ResponseEntity<EnrollmentResponse> request(@PathVariable UUID courseId, JwtAuthenticationToken auth) {
        if (!requestsEnabled) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "ENROLLMENT_REQUESTS_DISABLED",
                    "Enrollment requests are not enabled in this environment");
        }
        String traceId = MDC.get("traceId");
        if (traceId == null || traceId.isBlank()) {
            traceId = UUID.randomUUID().toString().replace("-", "");
        }
        EnrollmentResponse response = enrollments.request(userId(auth), courseId, traceId);
        return ResponseEntity.accepted().location(URI.create("/api/v1/enrollments/" + response.enrollmentId()))
                .body(response);
    }

    @GetMapping("/enrollments/{id}")
    @PreAuthorize("hasAnyRole('LEARNER','ADMIN')")
    public EnrollmentResponse get(@PathVariable UUID id, JwtAuthenticationToken auth) {
        boolean admin = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        return enrollments.get(id, userId(auth), admin);
    }

    @GetMapping("/enrollments")
    @PreAuthorize("hasRole('LEARNER')")
    public List<EnrollmentResponse> history(JwtAuthenticationToken auth) {
        return enrollments.history(userId(auth));
    }

    private static UUID userId(JwtAuthenticationToken auth) {
        return UUID.fromString(auth.getToken().getSubject());
    }
}
