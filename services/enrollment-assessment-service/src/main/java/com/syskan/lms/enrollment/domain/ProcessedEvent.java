package com.syskan.lms.enrollment.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

/** Read mapping. Writes use the atomic claim operation in ProcessedEventService. */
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
    private Instant processedAt;

    protected ProcessedEvent() {}

    public UUID getEventId() { return eventId; }
    public String getEventType() { return eventType; }
    public String getConsumerName() { return consumerName; }
    public Instant getProcessedAt() { return processedAt; }
}
