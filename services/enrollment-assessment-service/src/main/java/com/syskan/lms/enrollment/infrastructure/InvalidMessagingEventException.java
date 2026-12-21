package com.syskan.lms.enrollment.infrastructure;

/** An invalid wire message is permanent, not a reason to retry business processing. */
public class InvalidMessagingEventException extends RuntimeException {
    public InvalidMessagingEventException(String message) {
        super(message);
    }
}
