package com.syskan.lms.identity.api;

import java.time.Instant;
import java.util.List;

// The one error body every service returns (design §4.8), same fields as course- and review-service.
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
}
