package com.syskan.lms.course.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

// One row in the outbox table. Saved in the SAME transaction as the course change or saga reply.
@Entity
@Table(name = "outbox")
public class OutboxEvent extends BaseEntity {
    @Column(name = "aggregate_type", nullable = false, updatable = false, length = 100)
    private String aggregateType;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "aggregate_id", nullable = false, updatable = false, length = 36)
    private UUID aggregateId;

    @Column(name = "event_type", nullable = false, updatable = false, length = 100)
    private String eventType;

    @Column(nullable = false, updatable = false, length = 249)
    private String topic;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "message_key", nullable = false, updatable = false, length = 36)
    private UUID messageKey;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, updatable = false, columnDefinition = "JSON")
    private String payload;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private OutboxStatus status = OutboxStatus.NEW;

    @Column(name = "retry_count", nullable = false)
    private int retryCount;

    @Column(name = "next_attempt_at", nullable = false)
    private LocalDateTime nextAttemptAt;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    protected OutboxEvent() {
    }

    public OutboxEvent(UUID eventId, String aggregateType, UUID aggregateId, String eventType,
                       String topic, UUID messageKey, String payload, LocalDateTime nextAttemptAt) {
        super(eventId);
        this.aggregateType = aggregateType;
        this.aggregateId = aggregateId;
        this.eventType = eventType;
        this.topic = topic;
        this.messageKey = messageKey;
        this.payload = payload;
        this.nextAttemptAt = nextAttemptAt.truncatedTo(ChronoUnit.MICROS);
    }

    public void markSent(LocalDateTime sentAt) {
        this.publishedAt = sentAt.truncatedTo(ChronoUnit.MICROS);
        this.status = OutboxStatus.SENT;
    }

    public void recordFailure(LocalDateTime retryAt, int maxAttempts) {
        this.retryCount++;
        if (this.retryCount >= maxAttempts) {
            this.status = OutboxStatus.FAILED;
        } else {
            this.nextAttemptAt = retryAt.truncatedTo(ChronoUnit.MICROS);
        }
    }

    public String getAggregateType() { return aggregateType; }
    public UUID getAggregateId() { return aggregateId; }
    public String getEventType() { return eventType; }
    public String getTopic() { return topic; }
    public UUID getMessageKey() { return messageKey; }
    public String getPayload() { return payload; }
    public OutboxStatus getStatus() { return status; }
    public int getRetryCount() { return retryCount; }
    public LocalDateTime getNextAttemptAt() { return nextAttemptAt; }
    public LocalDateTime getPublishedAt() { return publishedAt; }
}
