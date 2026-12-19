package com.syskan.lms.course.api;

import com.syskan.lms.course.domain.CourseException;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class CourseExceptionHandler {
    @ExceptionHandler(CourseException.class)
    ResponseEntity<ApiError> business(CourseException error, HttpServletRequest request) {
        int status = switch (error.getCode()) {
            case "UNAUTHENTICATED" -> 401;
            case "FORBIDDEN", "NOT_COURSE_OWNER" -> 403;
            case "COURSE_NOT_FOUND", "CATEGORY_NOT_FOUND" -> 404;
            default -> 409;
        };
        return response(request, status, error.getCode(), error.getMessage(), List.of());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> validation(MethodArgumentNotValidException error, HttpServletRequest request) {
        var fields = error.getBindingResult().getFieldErrors().stream()
                .map(f -> new ApiError.FieldError(f.getField(), f.getDefaultMessage())).toList();
        return response(request, 400, "VALIDATION_FAILED", "Request validation failed", fields);
    }

    @ExceptionHandler({IllegalArgumentException.class, MethodArgumentTypeMismatchException.class,
            HttpMessageNotReadableException.class})
    ResponseEntity<ApiError> invalid(HttpServletRequest request) {
        return response(request, 400, "INVALID_REQUEST", "Invalid body or parameter", List.of());
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    ResponseEntity<ApiError> stale(HttpServletRequest request) {
        return response(request, 409, "CONCURRENT_UPDATE", "Reload the course before editing", List.of());
    }

    private ResponseEntity<ApiError> response(HttpServletRequest request, int status, String code,
                                              String message, List<ApiError.FieldError> fields) {
        String trace = MDC.get("traceId");
        return ResponseEntity.status(status).body(new ApiError(Instant.now(), status, code, message,
                request.getRequestURI(), trace == null ? UUID.randomUUID().toString() : trace, fields));
    }
}
