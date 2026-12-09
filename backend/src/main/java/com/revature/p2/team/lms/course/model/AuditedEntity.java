package com.revature.p2.team.lms.course.model;

import jakarta.persistence.Column;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

// Shared columns that every Module 2 table has in V10:
// id, is_active, created_at, created_by, modified_at, modified_by.
// @MappedSuperclass means this class has no table of its own; each entity
// that extends it gets these columns in its own table.
@MappedSuperclass
public abstract class AuditedEntity {

    // Default user name until real login data is passed in (matches the SQL default).
    static final String SYSTEM_USER = "system";

    // BIGINT AUTO_INCREMENT in MySQL, so the database creates the id.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Soft delete: rows are never removed, they are switched to inactive.
    @Column(name = "is_active", nullable = false)
    private Boolean active = Boolean.TRUE;

    // Stored as UTC so every teammate's machine writes the same times.
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "created_by", nullable = false, updatable = false, length = 100)
    private String createdBy = SYSTEM_USER;

    @Column(name = "modified_at", nullable = false)
    private LocalDateTime modifiedAt;

    @Column(name = "modified_by", nullable = false, length = 100)
    private String modifiedBy = SYSTEM_USER;

    // Runs once, just before the first INSERT.
    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        createdAt = now;
        modifiedAt = now;
    }

    // Runs before every UPDATE.
    @PreUpdate
    protected void onUpdate() {
        modifiedAt = LocalDateTime.now(ZoneOffset.UTC);
    }

    // The service calls this with the logged-in user's name.
    // A new row (no id yet) also records that user as its creator.
    public void recordChangeBy(String username) {
        if (id == null) {
            createdBy = username;
        }
        modifiedBy = username;
    }

    // Soft delete and restore. Nothing in Module 2 runs a SQL DELETE.
    public void deactivate() {
        active = Boolean.FALSE;
    }

    public void reactivate() {
        active = Boolean.TRUE;
    }

    public Long getId() {
        return id;
    }

    public boolean isActive() {
        return Boolean.TRUE.equals(active);
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public LocalDateTime getModifiedAt() {
        return modifiedAt;
    }

    public String getModifiedBy() {
        return modifiedBy;
    }
}