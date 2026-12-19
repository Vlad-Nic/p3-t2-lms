package com.syskan.lms.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.UUID;

// The common columns every identity_db table has (ADR 0001): id, created_at, updated_at,
// created_by, version. @MappedSuperclass = not a table itself; entities inherit these columns.
@MappedSuperclass
public abstract class BaseEntity {

    public static final String SYSTEM = "system";

    // Created in Java before saving, so the object has its id right away.
    // Stored as CHAR(36) through hibernate.type.preferred_uuid_jdbc_type in application.yml.
    @Id
    @Column(length = 36, nullable = false, updatable = false)
    private UUID id = UUID.randomUUID();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "created_by", nullable = false, updatable = false, length = 100)
    private String createdBy = SYSTEM;

    // Optimistic locking: Hibernate adds 1 on every update and refuses to save a stale copy.
    // null = "never saved", so Spring Data inserts it instead of merging.
    @Version
    @Column(nullable = false)
    private Long version;

    protected BaseEntity() {
    }

    protected BaseEntity(String createdBy) {
        this.createdBy = Objects.requireNonNull(createdBy, "createdBy is required");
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

    // DATETIME(6) keeps microseconds, so cut to micros: a value read back equals the value written.
    protected static Instant micros(Instant time) {
        return Objects.requireNonNull(time, "time is required").truncatedTo(ChronoUnit.MICROS);
    }

    public UUID getId() {
        return id;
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
