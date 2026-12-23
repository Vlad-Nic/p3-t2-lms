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
@Table(name = "reviews")
public class Review {

    @Id
    @Column(name = "id", nullable = false, updatable = false, length = 36)
    private UUID id;

    @Column(name = "enrollment_id", nullable = false, updatable = false, unique = true, length = 36)
    private UUID enrollmentId;

    @Column(name = "course_id", nullable = false, updatable = false, length = 36)
    private UUID courseId;

    @Column(name = "learner_id", nullable = false, updatable = false, length = 36)
    private UUID learnerId;

    @Column(name = "rating", nullable = false)
    private Integer rating;

    @Column(name = "comment", length = 2000)
    private String comment;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "moderation_status", nullable = false, length = 20)
    private ReviewModerationStatus moderationStatus = ReviewModerationStatus.VISIBLE;

    @Column(name = "moderated_by", length = 36)
    private UUID moderatedBy;

    @Column(name = "moderated_at")
    private Instant moderatedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "created_by", nullable = false, updatable = false, length = 100)
    private String createdBy;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected Review() {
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

    public Review(UUID enrollmentId, UUID courseId, UUID learnerId, Integer rating, String comment) {
        if (rating == null || rating < 1 || rating > 5) {
            throw new IllegalArgumentException("Rating must be between 1 and 5");
        }
        this.id = UUID.randomUUID();
        this.enrollmentId = Objects.requireNonNull(enrollmentId, "enrollmentId is required");
        this.courseId = Objects.requireNonNull(courseId, "courseId is required");
        this.learnerId = Objects.requireNonNull(learnerId, "learnerId is required");
        this.rating = rating;
        this.comment = comment;
        this.createdBy = learnerId.toString();
    }

    public void moderate(ReviewModerationStatus status, UUID moderator) {
        this.moderationStatus = Objects.requireNonNull(status, "status is required");
        this.moderatedBy = Objects.requireNonNull(moderator, "moderator is required");
        this.moderatedAt = now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getEnrollmentId() {
        return enrollmentId;
    }

    public UUID getCourseId() {
        return courseId;
    }

    public UUID getLearnerId() {
        return learnerId;
    }

    public Integer getRating() {
        return rating;
    }

    public String getComment() {
        return comment;
    }

    public ReviewModerationStatus getModerationStatus() {
        return moderationStatus;
    }

    public UUID getModeratedBy() {
        return moderatedBy;
    }

    public Instant getModeratedAt() {
        return moderatedAt;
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
