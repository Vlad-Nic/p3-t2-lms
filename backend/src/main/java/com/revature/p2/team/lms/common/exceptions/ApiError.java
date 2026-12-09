package com.revature.p2.team.lms.common.exceptions;

import java.time.Instant;
import java.util.List;

/**
 * The one error shape every API returns (agreed contract):
 * timestamp, status, code, message, path, fieldErrors, traceId.
 * Never include stack traces, SQL, password hashes or tokens.
 */
public record ApiError(
        Instant timestamp,
        int status,
        String code,
        String message,
        String path,
        List<FieldError> fieldErrors,
        String traceId) {

    public record FieldError(String field, String message) {
    }
}
