package com.syskan.lms.notification.messaging;

import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.Map;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

class EventMetricsTest {

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final EventMetrics metrics = new EventMetrics(registry);
    private final UUID learner = UUID.randomUUID();
    private final UUID course = UUID.randomUUID();

    @AfterEach
    void clearSynchronization() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void countsSagaOutcomesWithTheirReason() {
        metrics.processed(event("EnrollmentConfirmed", Map.of("learnerId", learner, "courseId", course)));
        metrics.processed(event("EnrollmentRejected", Map.of("learnerId", learner, "courseId", course,
                "reason", "COURSE_NOT_PUBLISHED")));
        metrics.processed(event("EnrollmentRejected", Map.of("learnerId", learner, "courseId", course,
                "reason", "free text, not a code")));

        assertThat(outcome("confirmed", "none")).isEqualTo(1);
        assertThat(outcome("rejected", "COURSE_NOT_PUBLISHED")).isEqualTo(1);
        assertThat(outcome("rejected", "OTHER")).isEqualTo(1);
        assertThat(consumed("EnrollmentRejected", "false")).isEqualTo(2);
    }

    @Test
    void otherEventsAreCountedButAreNotSagaOutcomes() {
        metrics.processed(event("CoursePublished", Map.of("courseId", course)));
        metrics.duplicate(event("CoursePublished", Map.of("courseId", course)));

        assertThat(consumed("CoursePublished", "false")).isEqualTo(1);
        assertThat(consumed("CoursePublished", "true")).isEqualTo(1);
        assertThat(registry.find(EventMetrics.SAGA_OUTCOMES).counters()).isEmpty();
    }

    @Test
    void insideATransactionNothingCountsUntilCommit() {
        TransactionSynchronizationManager.initSynchronization();
        metrics.processed(event("EnrollmentConfirmed", Map.of("learnerId", learner, "courseId", course)));

        assertThat(registry.find(EventMetrics.CONSUMED).counters()).isEmpty();
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        assertThat(outcome("confirmed", "none")).isEqualTo(1);
    }

    private double outcome(String outcome, String reason) {
        return registry.get(EventMetrics.SAGA_OUTCOMES).tag("outcome", outcome).tag("reason", reason).counter().count();
    }

    private double consumed(String type, String duplicate) {
        return registry.get(EventMetrics.CONSUMED).tag("type", type).tag("duplicate", duplicate).counter().count();
    }

    private LmsEvent event(String type, Map<String, Object> payload) {
        String key = payload.containsKey("learnerId") ? learner.toString() : course.toString();
        return new EventEnvelopeDecoder().decode(new ConsumerRecord<>("t", 0, 0L, key,
                Events.envelope(UUID.randomUUID(), type, payload))).orElseThrow();
    }
}
