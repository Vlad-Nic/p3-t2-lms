package com.syskan.lms.content.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.syskan.lms.content.common.exception.ApiException;
import com.syskan.lms.content.common.exception.NotFoundException;

import static org.junit.jupiter.api.Assertions.*;

class NotFoundExceptionTest {

    @Test
    void testConstructorSetsStatusAndCode() {
        NotFoundException exception = new NotFoundException("Course not found");

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatus());
        assertEquals("NOT_FOUND", exception.getCode());
        assertEquals("Course not found", exception.getMessage());
    }

    @Test
    void testIsApiException() {
        NotFoundException exception = new NotFoundException("Not found");

        assertInstanceOf(ApiException.class, exception);
    }

    @Test
    void testIsRuntimeException() {
        NotFoundException exception = new NotFoundException("Not found");

        assertInstanceOf(RuntimeException.class, exception);
    }

    @Test
    void testCanBeThrownAndCaught() {
        NotFoundException thrown = assertThrows(NotFoundException.class, () -> {
            throw new NotFoundException("Lesson not found");
        });

        assertEquals(HttpStatus.NOT_FOUND, thrown.getStatus());
        assertEquals("NOT_FOUND", thrown.getCode());
        assertEquals("Lesson not found", thrown.getMessage());
    }

    @Test
    void testCanBeCaughtAsApiException() {
        ApiException thrown = assertThrows(ApiException.class, () -> {
            throw new NotFoundException("Module not found");
        });

        assertEquals(HttpStatus.NOT_FOUND, thrown.getStatus());
        assertEquals("NOT_FOUND", thrown.getCode());
        assertEquals("Module not found", thrown.getMessage());
    }

    @Test
    void testNullMessage() {
        NotFoundException exception = new NotFoundException(null);

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatus());
        assertEquals("NOT_FOUND", exception.getCode());
        assertNull(exception.getMessage());
    }

    @Test
    void testEmptyMessage() {
        NotFoundException exception = new NotFoundException("");

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatus());
        assertEquals("NOT_FOUND", exception.getCode());
        assertEquals("", exception.getMessage());
    }
}