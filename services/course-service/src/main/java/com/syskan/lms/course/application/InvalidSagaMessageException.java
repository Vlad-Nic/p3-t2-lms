package com.syskan.lms.course.application;

// Thrown for malformed or contract-violating Kafka messages so the error handler sends them straight to the DLT.
public class InvalidSagaMessageException extends RuntimeException {
    public InvalidSagaMessageException(String message) {
        super(message);
    }
}
