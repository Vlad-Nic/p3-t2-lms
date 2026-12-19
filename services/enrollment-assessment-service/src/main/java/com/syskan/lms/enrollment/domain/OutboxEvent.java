package com.syskan.lms.enrollment.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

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

    // Complete immutable event envelope, including the event ID.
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
    private Instant nextAttemptAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    protected OutboxEvent() {}

    public OutboxEvent(UUID eventId, UUID actorId, String aggregateType,
                       UUID aggregateId, String eventType, String topic,
                       UUID messageKey, String payload, Instant nextAttemptAt) {
        super(actorId, eventId);
        this.aggregateType = Objects.requireNonNull(aggregateType, "aggregateType is required");
        this.aggregateId = Objects.requireNonNull(aggregateId, "aggregateId is required");
        this.eventType = Objects.requireNonNull(eventType, "eventType is required");
        this.topic = Objects.requireNonNull(topic, "topic is required");
        this.messageKey = Objects.requireNonNull(messageKey, "messageKey is required");
        this.payload = Objects.requireNonNull(payload, "payload is required");
        this.nextAttemptAt = micros(nextAttemptAt);
    }

    /** Call only after the broker has acknowledged the message. */
    public void markSent(Instant time) {
        requireNew();
        publishedAt = micros(time);
        status = OutboxStatus.SENT;
    }

    /**
     * Count failed publication attempts (including the initial send).
     * Leave the message unchanged for retry, or stop at the configured limit.
     */
    public void recordFailure(Instant nextAttempt, int maxAttempts) {
        requireNew();
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("maxAttempts must be at least 1");
        }
        Instant retryAt = micros(nextAttempt);
        retryCount = Math.incrementExact(retryCount);
        if (retryCount >= maxAttempts) {
            status = OutboxStatus.FAILED;
        } else {
            nextAttemptAt = retryAt;
        }
    }

    private void requireNew() {
        if (status != OutboxStatus.NEW) {
            throw new IllegalStateException("Outbox event is no longer NEW");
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
    public Instant getNextAttemptAt() { return nextAttemptAt; }
    public Instant getPublishedAt() { return publishedAt; }
}
