package com.syskan.lms.review.messaging;

import com.syskan.lms.review.domain.OutboxStatus;
import com.syskan.lms.review.infrastructure.OutboxRepository;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxRepository outbox;
    private final OutboxPublication publication;
    private final boolean enabled;
    private final int batchSize;

    public OutboxRelay(OutboxRepository outbox, OutboxPublication publication,
            @Value("${lms.outbox.enabled}") boolean enabled,
            @Value("${lms.outbox.batch-size}") int batchSize) {
        this.outbox = outbox;
        this.publication = publication;
        this.enabled = enabled;
        this.batchSize = batchSize;
    }

    @Scheduled(fixedDelayString = "${lms.outbox.poll-delay-ms}")
    public int poll() {
        if (!enabled) {
            return 0;
        }
        int sent = 0;
        for (UUID id : outbox.findDueIds(OutboxStatus.NEW, Instant.now(), PageRequest.of(0, batchSize))) {
            try {
                if (publication.publish(id)) {
                    sent++;
                }
            } catch (RuntimeException e) {
                log.warn("Outbox transaction failed eventId={} error={}", id, e.getClass().getSimpleName());
            }
        }
        return sent;
    }
}
