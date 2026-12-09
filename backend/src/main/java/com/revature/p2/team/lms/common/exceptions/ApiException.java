package com.revature.p2.team.lms.common.exceptions;

import org.springframework.http.HttpStatus;

/**
 * Base class for expected business errors. Throw it (or a subclass) from a service and
 * GlobalExceptionHandler turns it into an ApiError with this status and code.
 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public ApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }
}
