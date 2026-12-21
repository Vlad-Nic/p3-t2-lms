package com.syskan.lms.enrollment.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.UUID;

/** Common ADR 0001 columns. Application-generated UUID and nullable pre-insert version. */
@MappedSuperclass
public abstract class BaseEntity {
    @Id
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36, nullable = false, updatable = false)
    private UUID id = UUID.randomUUID();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "created_by", nullable = false, updatable = false, length = 100)
    private String createdBy;

    @Version
    @Column(nullable = false)
    private Long version;

    protected BaseEntity() {}

    protected BaseEntity(UUID creatorId) {
        this.createdBy = Objects.requireNonNull(creatorId, "creatorId is required").toString();
    }

    /** Allows a messaging record to share its ID with its event envelope. */
    protected BaseEntity(UUID creatorId, UUID id) {
        this(creatorId);
        this.id = Objects.requireNonNull(id, "id is required");
    }

    @PrePersist
    void onCreate() {
        createdAt = micros(Instant.now());
        updatedAt = createdAt;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = micros(Instant.now());
    }

    protected static Instant micros(Instant time) {
        return Objects.requireNonNull(time, "time is required").truncatedTo(ChronoUnit.MICROS);
    }

    public UUID getId() { return id; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public String getCreatedBy() { return createdBy; }
    public Long getVersion() { return version; }
}
