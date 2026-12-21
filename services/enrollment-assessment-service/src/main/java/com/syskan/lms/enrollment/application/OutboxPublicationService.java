package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.domain.OutboxEvent;
import com.syskan.lms.enrollment.domain.OutboxStatus;
import com.syskan.lms.enrollment.infrastructure.OutboxRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Service
public class OutboxPublicationService {
    private static final Logger log = LoggerFactory.getLogger(OutboxPublicationService.class);
    private final OutboxRepository outbox;
    private final KafkaTemplate<String, String> kafka;
    private final OutboxRetryPolicy retries;
    private final long retryDelayMs;
    private final long ackTimeoutMs;

    public OutboxPublicationService(OutboxRepository outbox, KafkaTemplate<String, String> kafka,
                                    OutboxRetryPolicy retries,
                                    @Value("${lms.outbox.retry-delay-ms}") long retryDelayMs,
                                    @Value("${lms.outbox.ack-timeout-ms}") long ackTimeoutMs) {
        if (retryDelayMs < 1 || ackTimeoutMs < 1) {
            throw new IllegalArgumentException("Outbox retry delay and acknowledgment timeout must be positive");
        }
        this.outbox = outbox;
        this.kafka = kafka;
        this.retries = retries;
        this.retryDelayMs = retryDelayMs;
        this.ackTimeoutMs = ackTimeoutMs;
    }

    /**
     * Lock one row in its own transaction through the Kafka acknowledgment.
     * Another relay must recheck the committed state after acquiring the lock.
     * A crash after acknowledgment but before DB commit can redeliver the same event ID.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void publish(UUID id) {
        OutboxEvent event = outbox.findByIdForUpdate(id).orElse(null);
        if (event == null || event.getStatus() != OutboxStatus.NEW
                || event.getNextAttemptAt().isAfter(Instant.now())) {
            return;
        }

        try {
            kafka.send(event.getTopic(), event.getMessageKey().toString(), event.getPayload())
                    .get(ackTimeoutMs, TimeUnit.MILLISECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            // Shutdown is not a confirmed send failure. Roll back, leaving the row eligible.
            throw new IllegalStateException("Interrupted waiting for Kafka acknowledgment", ex);
        } catch (ExecutionException | TimeoutException | RuntimeException ex) {
            retries.recordFailure(event, Instant.now().plusMillis(retryDelayMs));
            log.warn("Outbox publication failed: eventId={}, status={}, failedAttempts={}, error={}",
                    id, event.getStatus(), event.getRetryCount(), ex.getClass().getSimpleName());
            return;
        }

        // The managed entity is flushed/committed when this separate transaction completes.
        event.markSent(Instant.now());
    }
}
