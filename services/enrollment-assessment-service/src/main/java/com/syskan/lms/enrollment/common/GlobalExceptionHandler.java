package com.syskan.lms.enrollment.common;

import com.syskan.lms.enrollment.application.AssessmentProblem;

import jakarta.servlet.http.HttpServletRequest;

import java.util.List;

import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(AssessmentProblem.class)
    ResponseEntity<ApiError> assessment(AssessmentProblem ex, HttpServletRequest request) {

        HttpStatus status = switch (ex.getCode()) {

            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case INVALID_INPUT -> HttpStatus.BAD_REQUEST;
            case INVALID_STATE, INVALID_CONFIGURATION -> HttpStatus.CONFLICT;
            case ENROLLMENT_REQUIRED -> HttpStatus.FORBIDDEN;
        };

        return error(status, ex.getCode().name(), ex.getMessage(), request, List.of());
    }

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ApiError> api(ApiException ex, HttpServletRequest request) {

        return error(ex.getStatus(), ex.getCode(), ex.getMessage(), request, List.of());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> validation(MethodArgumentNotValidException ex, HttpServletRequest request) {

        List<ApiError.FieldError> fields = ex.getBindingResult().getFieldErrors().stream()
                .map(f -> new ApiError.FieldError(f.getField(), f.getDefaultMessage())).toList();

        return error(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Request validation failed", request, fields);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ApiError> unreadable(HttpMessageNotReadableException ex, HttpServletRequest request) {

        return error(HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST", "Request body is missing or invalid", request, List.of());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<ApiError> badParameter(MethodArgumentTypeMismatchException ex, HttpServletRequest request) {

        return error(HttpStatus.BAD_REQUEST, "INVALID_PARAMETER", "Invalid value for " + ex.getName(), request, List.of());
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ApiError> forbidden(AccessDeniedException ex, HttpServletRequest request) {

        return error(HttpStatus.FORBIDDEN, "FORBIDDEN", "Access denied", request, List.of());
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    ResponseEntity<ApiError> concurrentUpdate(ObjectOptimisticLockingFailureException ex, HttpServletRequest request) {

        return error(HttpStatus.CONFLICT, "CONCURRENT_UPDATE", "Data changed; reload and retry", request, List.of());
    }

    private ResponseEntity<ApiError> error(HttpStatus status, String code, String message,
                                           HttpServletRequest request, List<ApiError.FieldError> fields) {
                                            
        return ResponseEntity.status(status)
                .body(ApiError.of(status.value(), code, message, request.getRequestURI(), fields));
    }
}
