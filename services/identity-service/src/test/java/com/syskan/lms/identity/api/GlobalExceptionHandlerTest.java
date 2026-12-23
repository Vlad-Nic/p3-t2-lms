package com.syskan.lms.identity.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.syskan.lms.identity.domain.IdentityException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.ErrorResponseException;

// Every error keeps the ApiError shape (design §4.8), and nothing internal leaks into a 500.
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();
    private final MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/auth/login");

    @AfterEach
    void clearTrace() {
        MDC.clear();
    }

    @Test
    void eachIdentityCodeHasItsHttpStatus() {
        assertThat(GlobalExceptionHandler.statusFor(IdentityException.INVALID_CREDENTIALS)).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(GlobalExceptionHandler.statusFor(IdentityException.ACCOUNT_INACTIVE)).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(GlobalExceptionHandler.statusFor(IdentityException.ACCOUNT_LOCKED)).isEqualTo(HttpStatus.LOCKED);
        assertThat(GlobalExceptionHandler.statusFor(IdentityException.USER_NOT_FOUND)).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(GlobalExceptionHandler.statusFor(IdentityException.ROLES_REQUIRED)).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(GlobalExceptionHandler.statusFor(IdentityException.EMAIL_TAKEN)).isEqualTo(HttpStatus.CONFLICT);
        assertThat(GlobalExceptionHandler.statusFor(IdentityException.CANNOT_DEACTIVATE_SELF)).isEqualTo(HttpStatus.CONFLICT);
        assertThat(GlobalExceptionHandler.statusFor(IdentityException.CANNOT_REMOVE_OWN_ADMIN)).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void identityErrorBodyHasCodeMessagePathAndATraceId() {
        ResponseEntity<ApiError> response = handler.identity(
                new IdentityException(IdentityException.EMAIL_TAKEN, "An account with this email already exists"), request);

        ApiError body = response.getBody();
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(body.status()).isEqualTo(409);
        assertThat(body.code()).isEqualTo("EMAIL_TAKEN");
        assertThat(body.message()).isEqualTo("An account with this email already exists");
        assertThat(body.path()).isEqualTo("/api/v1/auth/login");
        assertThat(body.traceId()).isNotBlank();
        assertThat(body.timestamp()).isNotNull();
        assertThat(body.fieldErrors()).isEmpty();
    }

    @Test
    void traceIdComesFromTheLoggingContextWhenThereIsOne() {
        MDC.put("traceId", "trace-123");

        assertThat(handler.unreadable(request).getBody().traceId()).isEqualTo("trace-123");
    }

    @Test
    void malformedBodyIs400() {
        ResponseEntity<ApiError> response = handler.unreadable(request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().code()).isEqualTo("MALFORMED_REQUEST");
    }

    @Test
    void accessDeniedIs403() {
        assertThat(handler.denied(request).getBody().code()).isEqualTo("FORBIDDEN");
        assertThat(handler.denied(request).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void springErrorsKeepTheirStatus() {
        ResponseEntity<ApiError> response = handler.unexpected(
                new ErrorResponseException(HttpStatus.METHOD_NOT_ALLOWED), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
        assertThat(response.getBody().code()).isEqualTo("METHOD_NOT_ALLOWED");
    }

    @Test
    void unknownSpringStatusAndAnyOtherErrorBecomeA500WithoutDetails() {
        ResponseEntity<ApiError> odd = handler.unexpected(
                new ErrorResponseException(HttpStatusCode.valueOf(499)), request);
        ResponseEntity<ApiError> bug = handler.unexpected(
                new IllegalStateException("db password is hunter2"), request);

        assertThat(odd.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(bug.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(bug.getBody().code()).isEqualTo("INTERNAL_ERROR");
        assertThat(bug.getBody().message()).isEqualTo("Unexpected error").doesNotContain("hunter2");
    }
}
