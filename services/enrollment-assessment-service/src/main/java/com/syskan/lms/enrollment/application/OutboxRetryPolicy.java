package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.domain.OutboxEvent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;

/** Shared publication-attempt limit; the relay supplies the next retry time. */
@Component
public class OutboxRetryPolicy {
    private final int maxAttempts;

    public OutboxRetryPolicy(@Value("${lms.outbox.max-attempts}") int maxAttempts) {
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("lms.outbox.max-attempts must be at least 1");
        }
        this.maxAttempts = maxAttempts;
    }

    public void recordFailure(OutboxEvent event, Instant nextAttempt) {
        event.recordFailure(nextAttempt, maxAttempts);
    }
}
