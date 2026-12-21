package com.syskan.lms.course.infrastructure;

import com.syskan.lms.course.domain.OutboxEvent;
import com.syskan.lms.course.domain.OutboxStatus;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

// Relays due NEW outbox rows to Kafka. Waits for broker ack before marking SENT;
// records retries and marks FAILED after maxAttempts (MSG-001).
@Component
public class OutboxRelay {
    private final OutboxEventRepository outbox;
    private final KafkaTemplate<String, String> kafka;
    private final Clock clock;
    private final int maxAttempts;
    private final long retryDelayMs;

    public OutboxRelay(
            OutboxEventRepository outbox,
            KafkaTemplate<String, String> kafka,
            Clock clock,
            @Value("${lms.messaging.outbox.max-attempts:4}") int maxAttempts,
            @Value("${lms.messaging.outbox.retry-delay-ms:1000}") long retryDelayMs) {
        this.outbox = outbox;
        this.kafka = kafka;
        this.clock = clock;
        this.maxAttempts = maxAttempts;
        this.retryDelayMs = retryDelayMs;
    }

    @Transactional
    public int publishPending() {
        LocalDateTime now = LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
        List<OutboxEvent> due = outbox.findTop50ByStatusAndNextAttemptAtLessThanEqualOrderByCreatedAtAsc(
                OutboxStatus.NEW, now);
        int sent = 0;
        for (OutboxEvent event : due) {
            try {
                kafka.send(event.getTopic(), event.getMessageKey().toString(), event.getPayload())
                        .get(5, TimeUnit.SECONDS);
                event.markSent(now);
                sent++;
            } catch (Exception ex) {
                event.recordFailure(now.plusNanos(retryDelayMs * 1_000_000L), maxAttempts);
            }
            outbox.save(event);
        }
        return sent;
    }
}
