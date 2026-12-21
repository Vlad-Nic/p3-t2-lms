package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.domain.OutboxEvent;
import com.syskan.lms.enrollment.domain.OutboxStatus;
import com.syskan.lms.enrollment.infrastructure.OutboxRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
public class OutboxPublisher {
    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);
    private final OutboxRepository outbox;
    private final OutboxPublicationService publication;
    private final boolean enabled;
    private final int batchSize;

    public OutboxPublisher(OutboxRepository outbox, OutboxPublicationService publication,
                           @Value("${lms.outbox.enabled}") boolean enabled,
                           @Value("${lms.outbox.batch-size}") int batchSize) {
        if (batchSize < 1) {
            throw new IllegalArgumentException("Outbox batch size must be positive");
        }
        this.outbox = outbox;
        this.publication = publication;
        this.enabled = enabled;
        this.batchSize = batchSize;
    }

    // No outer transaction: each row is locked and committed independently.
    @Scheduled(fixedDelayString = "${lms.outbox.poll-delay-ms}")
    public void poll() {
        if (!enabled) {
            return;
        }
        var candidates = outbox.findByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAtAscCreatedAtAscIdAsc(
                OutboxStatus.NEW, Instant.now(), PageRequest.of(0, batchSize));
        for (OutboxEvent event : candidates) {
            if (Thread.currentThread().isInterrupted()) {
                return;
            }
            try {
                publication.publish(event.getId());
            } catch (RuntimeException ex) {
                // The per-row transaction rolled back. Keep the row for a future poll.
                log.warn("Outbox transaction failed: eventId={}, error={}",
                        event.getId(), ex.getClass().getSimpleName());
            }
        }
    }
}
