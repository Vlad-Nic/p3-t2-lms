package com.syskan.lms.content.exception;

import org.junit.jupiter.api.Test;

import com.syskan.lms.content.common.exception.InvalidOperationException;

import static org.junit.jupiter.api.Assertions.*;

class InvalidOperationExceptionTest {

    @Test
    void testMessageOnlyConstructor() {
        String message = "Operation cannot be performed";
        InvalidOperationException exception = new InvalidOperationException(message);

        assertEquals(message, exception.getMessage());
        assertNull(exception.getOperation());
        assertEquals(message, exception.getReason());
        assertNull(exception.getCause());
    }

    @Test
    void testOperationAndReasonConstructor() {
        InvalidOperationException exception =
                new InvalidOperationException("publishCourse", "Course has no modules");

        assertEquals("Invalid operation 'publishCourse': Course has no modules",
                exception.getMessage());
        assertEquals("publishCourse", exception.getOperation());
        assertEquals("Course has no modules", exception.getReason());
        assertNull(exception.getCause());
    }

    @Test
    void testMessageAndCauseConstructor() {
        Throwable cause = new IllegalStateException("root cause");
        InvalidOperationException exception =
                new InvalidOperationException("Operation failed", cause);

        assertEquals("Operation failed", exception.getMessage());
        assertNull(exception.getOperation());
        assertEquals("Operation failed", exception.getReason());
        assertSame(cause, exception.getCause());
    }

    @Test
    void testOperationReasonAndCauseConstructor() {
        Throwable cause = new IllegalStateException("root cause");
        InvalidOperationException exception =
                new InvalidOperationException("deleteModule", "Module is locked", cause);

        assertEquals("Invalid operation 'deleteModule': Module is locked",
                exception.getMessage());
        assertEquals("deleteModule", exception.getOperation());
        assertEquals("Module is locked", exception.getReason());
        assertSame(cause, exception.getCause());
    }

    @Test
    void testIsRuntimeException() {
        InvalidOperationException exception =
                new InvalidOperationException("Some error");

        assertInstanceOf(RuntimeException.class, exception);
    }

    @Test
    void testCanBeThrownAndCaught() {
        InvalidOperationException thrown = assertThrows(InvalidOperationException.class, () -> {
            throw new InvalidOperationException("enrollLearner", "Learner already enrolled");
        });

        assertEquals("Invalid operation 'enrollLearner': Learner already enrolled",
                thrown.getMessage());
        assertEquals("enrollLearner", thrown.getOperation());
        assertEquals("Learner already enrolled", thrown.getReason());
    }

    @Test
    void testNullOperationAndReason() {
        InvalidOperationException exception =
                new InvalidOperationException((String) null, (String) null);

        assertEquals("Invalid operation 'null': null", exception.getMessage());
        assertNull(exception.getOperation());
        assertNull(exception.getReason());
    }

    @Test
    void testNullMessageAndCause() {
        InvalidOperationException exception =
                new InvalidOperationException(null, (Throwable) null);

        assertNull(exception.getMessage());
        assertNull(exception.getOperation());
        assertNull(exception.getReason());
        assertNull(exception.getCause());
    }

    @Test
    void testNullOperationReasonAndCause() {
        Throwable cause = new IllegalStateException("root cause");
        InvalidOperationException exception =
                new InvalidOperationException(null, null, cause);

        assertEquals("Invalid operation 'null': null", exception.getMessage());
        assertNull(exception.getOperation());
        assertNull(exception.getReason());
        assertSame(cause, exception.getCause());
    }

    @Test
    void testEmptyOperationAndReason() {
        InvalidOperationException exception = new InvalidOperationException("", "");

        assertEquals("Invalid operation '': ", exception.getMessage());
        assertEquals("", exception.getOperation());
        assertEquals("", exception.getReason());
    }
}