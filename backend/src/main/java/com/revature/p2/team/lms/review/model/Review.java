package com.revature.p2.team.lms.review.model;

import java.time.Instant;
import java.util.Objects;

import com.revature.p2.team.lms.review.enums.ReviewModerationStatus;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "reviews")
public class Review {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "enrollment_id", nullable = false, unique = true)
    private Long enrollmentId;

    @Column(name = "course_id", nullable = false)
    private Long courseId;

    @Column(name = "learner_id", nullable = false)
    private Long learnerId;

    @Column(nullable = false)
    private Integer rating;

    @Column(length = 2000)
    private String content;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "moderation_status", nullable = false, length = 20)
    private ReviewModerationStatus moderationStatus = ReviewModerationStatus.WAITING;

    @Column(name = "created_by", length = 100, nullable = false, updatable = false)
    private String createdBy;

    @Column (name = "moderated_by", length = 100)
    private String moderatedBy;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "modified_at", nullable = false)
    private Instant modifiedAt;

    @Column (name = "modified_by", length = 100, nullable = false)
    private String modifiedBy;

    protected Review() {
    }

    public Review(Long enrollmentId, Long courseId, Long learnerId, Integer rating, String content) {
        if (rating == null || rating < 1 || rating > 5) {
            throw new IllegalArgumentException("Rating must be between 1 and 5");
        }
        this.enrollmentId = Objects.requireNonNull(enrollmentId, "enrollmentId is required");
        this.courseId = Objects.requireNonNull(courseId, "courseId is required");
        this.learnerId = Objects.requireNonNull(learnerId, "learnerId is required");
        this.rating = rating;
        this.content = content;
        this.createdBy = learnerId.toString();
        this.modifiedBy = createdBy;
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        modifiedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        modifiedAt = Instant.now();
    }

    public void moderate(ReviewModerationStatus status, String moderator) {
        this.moderationStatus = status;
        this.moderatedBy = moderator;
        this.modifiedBy = moderator;
    }

    public void deactivate(String deletedBy) {
        this.active = false;
        this.modifiedBy = deletedBy;
    }

    public Long getId() {
        return id;
    }

    public Long getEnrollmentId() {
        return enrollmentId;
    }

    public Long getCourseId() {
        return courseId;
    }

    public Long getLearnerId() {
        return learnerId;
    }

    public Integer getRating() {
        return rating;
    }

    public String getContent() {
        return content;
    }

    public ReviewModerationStatus getModerationStatus() {
        return moderationStatus;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getModifiedAt() {
        return modifiedAt;
    }

    public boolean isActive() {
        return active;
    }

    public String getModeratedBy() {
        return moderatedBy;
    }

    public String getModifiedBy() {
        return modifiedBy;
    }
}
