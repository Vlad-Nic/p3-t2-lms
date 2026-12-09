package com.revature.p2.team.lms.common.exceptions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.revature.p2.team.lms.common.logging.TraceIdFilter;
import java.sql.SQLException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.core.MethodParameter;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** Unit tests for each branch of the shared error handler. */
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();
    private final MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/things");

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void apiExceptionKeepsItsStatusAndCode() {
        MDC.put(TraceIdFilter.MDC_KEY, "trace-1234");
        ResponseEntity<ApiError> res = handler.handleApi(new ConflictException("DUPLICATE", "Already there"), request);

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(res.getBody().code()).isEqualTo("DUPLICATE");
        assertThat(res.getBody().message()).isEqualTo("Already there");
        assertThat(res.getBody().path()).isEqualTo("/api/v1/things");
        assertThat(res.getBody().traceId()).isEqualTo("trace-1234");
        assertThat(res.getBody().timestamp()).isNotNull();
    }

    @Test
    void notFoundIs404() {
        ResponseEntity<ApiError> res = handler.handleApi(new NotFoundException("Course not found"), request);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(res.getBody().code()).isEqualTo("NOT_FOUND");
    }

    @Test
    void malformedBodyIs400() {
        HttpMessageNotReadableException ex = new HttpMessageNotReadableException("bad json", mock(HttpInputMessage.class));
        ResponseEntity<ApiError> res = handler.handleUnreadable(ex, request);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(res.getBody().code()).isEqualTo("MALFORMED_REQUEST");
    }

    @Test
    void dataIntegrityIs409WithoutSqlDetails() {
        DataIntegrityViolationException ex =
                new DataIntegrityViolationException("x", new SQLException("Duplicate entry for key uk_secret_name"));
        ResponseEntity<ApiError> res = handler.handleDataIntegrity(ex, request);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(res.getBody().message()).doesNotContain("uk_secret_name");
    }

    @Test
    void authenticationIs401WithBearerChallenge() {
        ResponseEntity<ApiError> res = handler.handleAuthentication(new BadCredentialsException("bad"), request);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(res.getHeaders().getFirst(HttpHeaders.WWW_AUTHENTICATE)).isEqualTo("Bearer");
        assertThat(res.getBody().code()).isEqualTo("UNAUTHORIZED");
    }

    @Test
    void accessDeniedIs403() {
        ResponseEntity<ApiError> res = handler.handleAccessDenied(new AccessDeniedException("no"), request);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(res.getBody().code()).isEqualTo("FORBIDDEN");
    }

    @Test
    void springMvcExceptionKeepsItsStatus() {
        ResponseEntity<ApiError> res = handler.handleOther(new HttpRequestMethodNotSupportedException("DELETE"), request);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
        assertThat(res.getBody().code()).isEqualTo("METHOD_NOT_ALLOWED");
    }

    @Test
    void unexpectedExceptionIs500WithoutDetails() {
        ResponseEntity<ApiError> res = handler.handleOther(new IllegalStateException("db password is hunter2"), request);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(res.getBody().code()).isEqualTo("INTERNAL_ERROR");
        assertThat(res.getBody().message()).doesNotContain("hunter2");
        assertThat(res.getBody().fieldErrors()).isEmpty();
    }

    @Test
    void wrongPathVariableTypeIs400() {
        MethodArgumentTypeMismatchException ex = new MethodArgumentTypeMismatchException(
                "abc", Long.class, "courseId", mock(MethodParameter.class), new NumberFormatException());
        ResponseEntity<ApiError> res = handler.handleTypeMismatch(ex, request);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(res.getBody().code()).isEqualTo("INVALID_PARAMETER");
        assertThat(res.getBody().message()).contains("courseId");
    }
}
