package com.syskan.lms.enrollment.common;

import java.time.Instant;
import java.util.List;
import org.slf4j.MDC;

public record ApiError(Instant timestamp, int status, String code, String message,
                       String path, String traceId, List<FieldError> fieldErrors) {

    public record FieldError(String field, String message) {}

    public static ApiError of(int status, String code, String message, String path, List<FieldError> fields) {
        
        return new ApiError(Instant.now(), status, code, message, path, MDC.get("traceId"), fields);
    }
}
