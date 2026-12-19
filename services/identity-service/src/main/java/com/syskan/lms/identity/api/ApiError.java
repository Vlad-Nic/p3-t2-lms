package com.syskan.lms.identity.api;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;

// The one error body every service returns (design §4.8), same fields as course- and review-service.
// Used by GlobalExceptionHandler (errors in controllers) and SecurityErrorHandler (401/403 from
// the security filters), so every error looks the same.
public record ApiError(
        Instant timestamp,
        int status,
        String code,
        String message,
        String path,
        String traceId,
        List<FieldError> fieldErrors) {

    public record FieldError(String field, String message) {
    }

    public static ApiError of(HttpServletRequest request, HttpStatus status, String code, String message,
                              List<FieldError> fieldErrors) {
        String trace = MDC.get("traceId");
        return new ApiError(Instant.now(), status.value(), code, message, request.getRequestURI(),
                trace == null ? UUID.randomUUID().toString() : trace, fieldErrors);
    }
}
