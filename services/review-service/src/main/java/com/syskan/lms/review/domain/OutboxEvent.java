package com.syskan.lms.review.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "outbox")
public class OutboxEvent {

    @Id
    @Column(name = "id", nullable = false, updatable = false, length = 36)
    private UUID id;

    @Column(name = "aggregate_type", nullable = false, updatable = false, length = 100)
    private String aggregateType;

    @Column(name = "aggregate_id", nullable = false, updatable = false, length = 36)
    private UUID aggregateId;

    @Column(name = "event_type", nullable = false, updatable = false, length = 100)
    private String eventType;

    @Column(name = "topic", nullable = false, updatable = false, length = 249)
    private String topic;

    @Column(name = "message_key", nullable = false, updatable = false, length = 36)
    private UUID messageKey;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "payload", nullable = false, updatable = false, columnDefinition = "JSON")
    private String payload;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status", nullable = false, length = 20)
    private OutboxStatus status;

    @Column(name = "retry_count", nullable = false)
    private int retryCount;

    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "created_by", nullable = false, updatable = false, length = 100)
    private String createdBy;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected OutboxEvent() {
    }

    public OutboxEvent(UUID eventId, String aggregateType, UUID aggregateId, String eventType, String topic,
            UUID messageKey, String payload) {
        this.id = Objects.requireNonNull(eventId, "eventId is required");
        this.aggregateType = Objects.requireNonNull(aggregateType, "aggregateType is required");
        this.aggregateId = Objects.requireNonNull(aggregateId, "aggregateId is required");
        this.eventType = Objects.requireNonNull(eventType, "eventType is required");
        this.topic = Objects.requireNonNull(topic, "topic is required");
        this.messageKey = Objects.requireNonNull(messageKey, "messageKey is required");
        this.payload = Objects.requireNonNull(payload, "payload is required");
        this.status = OutboxStatus.NEW;
        this.nextAttemptAt = now();
        this.createdBy = "system";
    }

    public void markSent(Instant sentAt) {
        this.status = OutboxStatus.SENT;
        this.publishedAt = sentAt.truncatedTo(ChronoUnit.MICROS);
    }

    public void recordFailure(Instant retryAt, int maxAttempts) {
        this.retryCount++;
        if (this.retryCount >= maxAttempts) {
            this.status = OutboxStatus.FAILED;
        } else {
            this.nextAttemptAt = retryAt.truncatedTo(ChronoUnit.MICROS);
        }
    }

    public boolean isDue(Instant at) {
        return status == OutboxStatus.NEW && !nextAttemptAt.isAfter(at);
    }

    @PrePersist
    void onCreate() {
        createdAt = now();
        updatedAt = createdAt;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = now();
    }

    static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    public UUID getId() {
        return id;
    }

    public String getAggregateType() {
        return aggregateType;
    }

    public UUID getAggregateId() {
        return aggregateId;
    }

    public String getEventType() {
        return eventType;
    }

    public String getTopic() {
        return topic;
    }

    public UUID getMessageKey() {
        return messageKey;
    }

    public String getPayload() {
        return payload;
    }

    public OutboxStatus getStatus() {
        return status;
    }

    public int getRetryCount() {
        return retryCount;
    }

    public Instant getNextAttemptAt() {
        return nextAttemptAt;
    }

    public Instant getPublishedAt() {
        return publishedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public Long getVersion() {
        return version;
    }
}
