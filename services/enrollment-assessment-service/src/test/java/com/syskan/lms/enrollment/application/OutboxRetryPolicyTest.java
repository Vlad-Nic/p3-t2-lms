package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.domain.OutboxEvent;
import com.syskan.lms.enrollment.domain.OutboxStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

class OutboxRetryPolicyTest {
    @Test
    void configuredLimitIncludesInitialSend() {
        Instant now = Instant.now();
        OutboxEvent event = new OutboxEvent(UUID.randomUUID(), UUID.randomUUID(), "ENROLLMENT",
                UUID.randomUUID(), "EnrollmentRequested", "lms.enrollment.events",
                UUID.randomUUID(), "{}", now);
        OutboxRetryPolicy policy = new OutboxRetryPolicy(1);
        policy.recordFailure(event, now.plusSeconds(5));
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.FAILED);
        assertThat(event.getRetryCount()).isEqualTo(1);
    }

    @Test
    void invalidConfigurationIsRejected() {
        assertThatThrownBy(() -> new OutboxRetryPolicy(0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
