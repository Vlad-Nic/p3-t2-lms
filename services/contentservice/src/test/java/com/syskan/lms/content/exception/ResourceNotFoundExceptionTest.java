package com.syskan.lms.content.exception;

import org.junit.jupiter.api.Test;

import com.syskan.lms.content.common.exception.ResourceNotFoundException;

import static org.junit.jupiter.api.Assertions.*;

class ResourceNotFoundExceptionTest {

    @Test
    void testMessageOnlyConstructor() {
        String message = "Resource not found";
        ResourceNotFoundException exception = new ResourceNotFoundException(message);

        assertEquals(message, exception.getMessage());
        assertNull(exception.getResourceType());
        assertNull(exception.getResourceId());
        assertNull(exception.getCause());
    }

    @Test
    void testResourceTypeAndIdConstructor() {
        ResourceNotFoundException exception = new ResourceNotFoundException("Course", "abc-123");

        assertEquals("Course not found with id: abc-123", exception.getMessage());
        assertEquals("Course", exception.getResourceType());
        assertEquals("abc-123", exception.getResourceId());
        assertNull(exception.getCause());
    }

    @Test
    void testResourceTypeIdAndMessageConstructor() {
        ResourceNotFoundException exception =
                new ResourceNotFoundException("Lesson", 42, "Custom lesson message");

        assertEquals("Custom lesson message", exception.getMessage());
        assertEquals("Lesson", exception.getResourceType());
        assertEquals(42, exception.getResourceId());
        assertNull(exception.getCause());
    }

    @Test
    void testMessageAndCauseConstructor() {
        Throwable cause = new IllegalStateException("root cause");
        ResourceNotFoundException exception = new ResourceNotFoundException("Not found", cause);

        assertEquals("Not found", exception.getMessage());
        assertNull(exception.getResourceType());
        assertNull(exception.getResourceId());
        assertSame(cause, exception.getCause());
    }

    @Test
    void testResourceTypeIdAndCauseConstructor() {
        Throwable cause = new IllegalStateException("root cause");
        ResourceNotFoundException exception =
                new ResourceNotFoundException("Module", "mod-1", cause);

        assertEquals("Module not found with id: mod-1", exception.getMessage());
        assertEquals("Module", exception.getResourceType());
        assertEquals("mod-1", exception.getResourceId());
        assertSame(cause, exception.getCause());
    }

    @Test
    void testIsRuntimeException() {
        ResourceNotFoundException exception = new ResourceNotFoundException("Not found");

        assertInstanceOf(RuntimeException.class, exception);
    }

    @Test
    void testCanBeThrownAndCaught() {
        ResourceNotFoundException thrown = assertThrows(ResourceNotFoundException.class, () -> {
            throw new ResourceNotFoundException("Course", "course-1");
        });

        assertEquals("Course not found with id: course-1", thrown.getMessage());
        assertEquals("Course", thrown.getResourceType());
        assertEquals("course-1", thrown.getResourceId());
    }

    @Test
    void testResourceIdAsUuid() {
        java.util.UUID id = java.util.UUID.randomUUID();
        ResourceNotFoundException exception = new ResourceNotFoundException("User", id);

        assertEquals("User", exception.getResourceType());
        assertSame(id, exception.getResourceId());
        assertEquals("User not found with id: " + id, exception.getMessage());
    }

    @Test
    void testNullResourceTypeAndId() {
        ResourceNotFoundException exception = new ResourceNotFoundException(null, null);

        //assertEquals("null not found with id: null", exception.getMessage());
        assertNull(exception.getResourceType());
        assertNull(exception.getResourceId());
    }

    @Test
    void testNullMessageAndCause() {
        ResourceNotFoundException exception = new ResourceNotFoundException(null, (Throwable) null);

        assertNull(exception.getMessage());
        assertNull(exception.getCause());
        assertNull(exception.getResourceType());
        assertNull(exception.getResourceId());
    }
}
