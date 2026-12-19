package com.syskan.lms.identity.api;

import com.syskan.lms.identity.domain.IdentityException;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

// Turns every error into an ApiError body. Unexpected errors become a plain 500 with no
// details (the stack trace goes to the log only).
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(IdentityException.class)
    ResponseEntity<ApiError> identity(IdentityException error, HttpServletRequest request) {
        return response(request, statusFor(error.getCode()), error.getCode(), error.getMessage(), List.of());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> validation(MethodArgumentNotValidException error, HttpServletRequest request) {
        List<ApiError.FieldError> fields = error.getBindingResult().getFieldErrors().stream()
                .map(f -> new ApiError.FieldError(f.getField(), f.getDefaultMessage()))
                .toList();
        return response(request, HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Request validation failed", fields);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ApiError> unreadable(HttpServletRequest request) {
        return response(request, HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST", "Request body is missing or invalid",
                List.of());
    }

    // @PreAuthorize refusals (PR 3 admin endpoints) stay a 403, not a 500.
    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ApiError> denied(HttpServletRequest request) {
        return response(request, HttpStatus.FORBIDDEN, "FORBIDDEN", "You are not allowed to do this", List.of());
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> unexpected(Exception error, HttpServletRequest request) {
        // Spring's own errors (405 wrong method, 404 no such path...) keep their status.
        if (error instanceof ErrorResponse springError) {
            HttpStatus status = HttpStatus.resolve(springError.getStatusCode().value());
            if (status != null) {
                return response(request, status, status.name(), status.getReasonPhrase(), List.of());
            }
        }
        log.error("Unexpected error on {}", request.getRequestURI(), error);
        return response(request, HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "Unexpected error", List.of());
    }

    static HttpStatus statusFor(String code) {
        return switch (code) {
            case IdentityException.INVALID_CREDENTIALS -> HttpStatus.UNAUTHORIZED;
            case IdentityException.ACCOUNT_INACTIVE -> HttpStatus.FORBIDDEN;
            case IdentityException.ACCOUNT_LOCKED -> HttpStatus.LOCKED;
            case IdentityException.USER_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case IdentityException.ROLES_REQUIRED -> HttpStatus.BAD_REQUEST;
            default -> HttpStatus.CONFLICT;
        };
    }

    private static ResponseEntity<ApiError> response(HttpServletRequest request, HttpStatus status, String code,
                                                     String message, List<ApiError.FieldError> fields) {
        String trace = MDC.get("traceId");
        ApiError body = new ApiError(Instant.now(), status.value(), code, message, request.getRequestURI(),
                trace == null ? UUID.randomUUID().toString() : trace, fields);
        return ResponseEntity.status(status).body(body);
    }
}
