package com.syskan.lms.content.common.exception;

/**
 * Exception thrown when an operation is not valid in the current state
 * or context of the application.
 */
public class InvalidOperationException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String operation;
    private final String reason;

    public InvalidOperationException(String message) {
        super(message);
        this.operation = null;
        this.reason = message;
    }

    public InvalidOperationException(String operation, String reason) {
        super(String.format("Invalid operation '%s': %s", operation, reason));
        this.operation = operation;
        this.reason = reason;
    }

    public InvalidOperationException(String message, Throwable cause) {
        super(message, cause);
        this.operation = null;
        this.reason = message;
    }

    public InvalidOperationException(String operation, String reason, Throwable cause) {
        super(String.format("Invalid operation '%s': %s", operation, reason), cause);
        this.operation = operation;
        this.reason = reason;
    }

    public String getOperation() {
        return operation;
    }

    public String getReason() {
        return reason;
    }
}