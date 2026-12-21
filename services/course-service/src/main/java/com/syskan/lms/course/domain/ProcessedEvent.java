package com.syskan.lms.course.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

// Idempotency log for consumed Kafka events (unique on consumer_name + event_id).
@Entity
@Table(name = "processed_events")
public class ProcessedEvent extends BaseEntity {
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "event_id", nullable = false, updatable = false, length = 36)
    private UUID eventId;

    @Column(name = "event_type", nullable = false, updatable = false, length = 100)
    private String eventType;

    @Column(name = "consumer_name", nullable = false, updatable = false, length = 100)
    private String consumerName;

    @Column(name = "processed_at", nullable = false, updatable = false)
    private LocalDateTime processedAt;

    protected ProcessedEvent() {
    }

    public ProcessedEvent(UUID eventId, String eventType, String consumerName, LocalDateTime processedAt) {
        this.eventId = eventId;
        this.eventType = eventType;
        this.consumerName = consumerName;
        this.processedAt = processedAt.truncatedTo(ChronoUnit.MICROS);
    }

    public UUID getEventId() { return eventId; }
    public String getEventType() { return eventType; }
    public String getConsumerName() { return consumerName; }
    public LocalDateTime getProcessedAt() { return processedAt; }
}
