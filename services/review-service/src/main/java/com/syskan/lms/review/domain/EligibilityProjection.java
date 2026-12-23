package com.syskan.lms.review.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "eligibility_projection")
public class EligibilityProjection {

    public static final String CREATED_BY = "system";

    @Id
    @Column(name = "id", nullable = false, updatable = false, length = 36)
    private UUID id;

    @Column(name = "enrollment_id", nullable = false, updatable = false, unique = true, length = 36)
    private UUID enrollmentId;

    @Column(name = "learner_id", nullable = false, updatable = false, length = 36)
    private UUID learnerId;

    @Column(name = "course_id", nullable = false, updatable = false, length = 36)
    private UUID courseId;

    @Column(name = "completed_at", nullable = false)
    private Instant completedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "created_by", nullable = false, updatable = false, length = 100)
    private String createdBy;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected EligibilityProjection() {
    }

    @PrePersist
    void onCreate() {
        createdAt = now();
        updatedAt = createdAt;
    }

    static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    public EligibilityProjection(UUID enrollmentId, UUID learnerId, UUID courseId, Instant completedAt) {
        this.id = UUID.randomUUID();
        this.enrollmentId = Objects.requireNonNull(enrollmentId, "enrollmentId is required");
        this.learnerId = Objects.requireNonNull(learnerId, "learnerId is required");
        this.courseId = Objects.requireNonNull(courseId, "courseId is required");
        this.completedAt = Objects.requireNonNull(completedAt, "completedAt is required");
        this.createdBy = CREATED_BY;
    }

    public boolean isOwnedBy(UUID userId) {
        return learnerId.equals(userId);
    }

    public UUID getId() {
        return id;
    }

    public UUID getEnrollmentId() {
        return enrollmentId;
    }

    public UUID getLearnerId() {
        return learnerId;
    }

    public UUID getCourseId() {
        return courseId;
    }

    public Instant getCompletedAt() {
        return completedAt;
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
