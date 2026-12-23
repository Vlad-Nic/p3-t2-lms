package com.syskan.lms.course.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Version;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

// The common columns every course_db table has (design §4.2):
// id, created_at, updated_at, created_by, version.
// @MappedSuperclass = not a table itself; Category and Course inherit these columns.
@MappedSuperclass
public abstract class BaseEntity {

    static final String SYSTEM_USER = "system";

    // The UUID is created in Java, before saving, so the object has its id right away.
    // CHAR = stored as the 36-character text column from V1__baseline.sql.
    @Id
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36, nullable = false, updatable = false)
    private UUID id = UUID.randomUUID();

    protected BaseEntity() {
    }

    protected BaseEntity(UUID id) {
        this.id = id;
    }

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    // Stays "system" until the security step tells us the real user.
    @Column(name = "created_by", nullable = false, updatable = false, length = 100)
    private String createdBy = SYSTEM_USER;

    // Optimistic locking (decision B8): Hibernate adds 1 on every update and refuses to save
    // a copy whose version is older than the row's. null = "never saved", so Spring Data inserts it.
    @Version
    @Column(nullable = false)
    private Long version;

    // Runs just before the INSERT. Times are UTC, cut to microseconds because DATETIME(6) keeps 6 digits.
    @PrePersist
    void onCreate() {
        createdAt = nowUtc();
        updatedAt = createdAt;
    }

    // Runs just before every UPDATE.
    @PreUpdate
    void onUpdate() {
        updatedAt = nowUtc();
    }

    private static LocalDateTime nowUtc() {
        return LocalDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
    }

    public UUID getId() {
        return id;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public Long getVersion() {
        return version;
    }
}
