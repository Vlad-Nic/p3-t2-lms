package com.syskan.lms.course.config;

import com.syskan.lms.course.infrastructure.OutboxRelay;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

// Runs OutboxRelay on a fixed delay so CoursePublished and CourseArchived ship to Kafka
// automatically without waiting for a ValidateCourse command to arrive.
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "lms.messaging.outbox.relay-enabled", havingValue = "true")
public class OutboxSchedulingConfig {
    private final OutboxRelay relay;

    public OutboxSchedulingConfig(OutboxRelay relay) {
        this.relay = relay;
    }

    @Scheduled(fixedDelayString = "${lms.messaging.outbox.poll-interval-ms:1000}")
    public void relayPendingEvents() {
        relay.publishPending();
    }
}
