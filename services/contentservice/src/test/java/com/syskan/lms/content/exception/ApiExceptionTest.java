package com.syskan.lms.content.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.syskan.lms.content.common.exception.ApiException;

import static org.junit.jupiter.api.Assertions.*;

class ApiExceptionTest {

    @Test
    void testConstructorAndGetters() {
        HttpStatus status = HttpStatus.NOT_FOUND;
        String code = "RESOURCE_NOT_FOUND";
        String message = "The requested resource was not found";

        ApiException exception = new ApiException(status, code, message);

        assertEquals(status, exception.getStatus());
        assertEquals(code, exception.getCode());
        assertEquals(message, exception.getMessage());
    }

    @Test
    void testIsRuntimeException() {
        ApiException exception = new ApiException(
                HttpStatus.BAD_REQUEST, "BAD_REQUEST", "Invalid request");

        assertInstanceOf(RuntimeException.class, exception);
    }

    @Test
    void testCanBeThrownAndCaught() {
        ApiException thrown = assertThrows(ApiException.class, () -> {
            throw new ApiException(HttpStatus.CONFLICT, "DUPLICATE", "Resource already exists");
        });

        assertEquals(HttpStatus.CONFLICT, thrown.getStatus());
        assertEquals("DUPLICATE", thrown.getCode());
        assertEquals("Resource already exists", thrown.getMessage());
    }

    @Test
    void testWithNullValues() {
        ApiException exception = new ApiException(null, null, null);

        assertNull(exception.getStatus());
        assertNull(exception.getCode());
        assertNull(exception.getMessage());
    }

    @Test
    void testWithVariousHttpStatuses() {
        ApiException notFound = new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Not found");
        assertEquals(HttpStatus.NOT_FOUND, notFound.getStatus());
        assertEquals(404, notFound.getStatus().value());

        ApiException unauthorized = new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Unauthorized");
        assertEquals(HttpStatus.UNAUTHORIZED, unauthorized.getStatus());
        assertEquals(401, unauthorized.getStatus().value());

        ApiException internalError = new ApiException(
                HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "Internal error");
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, internalError.getStatus());
        assertEquals(500, internalError.getStatus().value());
    }

    @Test
    void testWithEmptyStrings() {
        ApiException exception = new ApiException(HttpStatus.BAD_REQUEST, "", "");

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
        assertEquals("", exception.getCode());
        assertEquals("", exception.getMessage());
    }

    @Test
    void testStackTraceIsPopulated() {
        ApiException exception = new ApiException(
                HttpStatus.BAD_REQUEST, "BAD_REQUEST", "Invalid request");

        assertNotNull(exception.getStackTrace());
        assertTrue(exception.getStackTrace().length > 0);
    }

    @Test
    void testSubclassInheritsBehavior() {
        class CustomApiException extends ApiException {
            CustomApiException(String message) {
                super(HttpStatus.UNPROCESSABLE_ENTITY, "CUSTOM_ERROR", message);
            }
        }

        CustomApiException exception = new CustomApiException("Custom message");

        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, exception.getStatus());
        assertEquals("CUSTOM_ERROR", exception.getCode());
        assertEquals("Custom message", exception.getMessage());
    }
}