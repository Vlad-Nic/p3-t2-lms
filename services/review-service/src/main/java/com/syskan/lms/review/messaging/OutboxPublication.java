package com.syskan.lms.review.messaging;

import com.syskan.lms.review.domain.OutboxEvent;
import com.syskan.lms.review.infrastructure.OutboxRepository;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OutboxPublication {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublication.class);

    private final OutboxRepository outbox;
    private final KafkaTemplate<String, String> kafka;
    private final int maxAttempts;
    private final long retryDelayMs;
    private final long ackTimeoutMs;

    public OutboxPublication(OutboxRepository outbox, KafkaTemplate<String, String> kafka,
            @Value("${lms.outbox.max-attempts}") int maxAttempts,
            @Value("${lms.outbox.retry-delay-ms}") long retryDelayMs,
            @Value("${lms.outbox.ack-timeout-ms}") long ackTimeoutMs) {
        this.outbox = outbox;
        this.kafka = kafka;
        this.maxAttempts = maxAttempts;
        this.retryDelayMs = retryDelayMs;
        this.ackTimeoutMs = ackTimeoutMs;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean publish(UUID id) {
        OutboxEvent event = outbox.findByIdForUpdate(id).orElse(null);
        if (event == null || !event.isDue(Instant.now())) {
            return false;
        }
        try {
            kafka.send(event.getTopic(), event.getMessageKey().toString(), event.getPayload())
                    .get(ackTimeoutMs, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted waiting for Kafka acknowledgment", e);
        } catch (ExecutionException | TimeoutException | RuntimeException e) {
            event.recordFailure(Instant.now().plusMillis(retryDelayMs), maxAttempts);
            log.warn("Outbox publication failed eventId={} status={} attempts={} error={}",
                    id, event.getStatus(), event.getRetryCount(), e.getClass().getSimpleName());
            return false;
        }
        event.markSent(Instant.now());
        return true;
    }
}
