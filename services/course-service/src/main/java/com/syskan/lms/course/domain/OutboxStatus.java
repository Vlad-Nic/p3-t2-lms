package com.syskan.lms.course.domain;

// Outbox delivery lifecycle (MSG-001): NEW -> SENT on broker ack, or FAILED after max retries.
public enum OutboxStatus {
    NEW,
    SENT,
    FAILED
}
