package com.syskan.lms.enrollment.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "enrollments")
public class Enrollment extends BaseEntity {
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "learner_id", nullable = false, updatable = false, length = 36)
    private UUID learnerId;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "course_id", nullable = false, updatable = false, length = 36)
    private UUID courseId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private EnrollmentStatus status = EnrollmentStatus.PENDING;

    @Column(name = "rejection_reason", length = 255)
    private String rejectionReason;

    @Column(name = "requested_at", nullable = false, updatable = false)
    private Instant requestedAt;

    @Column(name = "decided_at")
    private Instant decidedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    // live_slot is calculated by MySQL; it is intentionally not mapped or written.
    protected Enrollment() {}

    public Enrollment(UUID learnerId, UUID courseId, Instant requestedAt) {
        super(learnerId);
        this.learnerId = learnerId;
        this.courseId = Objects.requireNonNull(courseId, "courseId is required");
        this.requestedAt = micros(requestedAt);
    }

    public void confirm(Instant time) {
        requirePending();
        decidedAt = micros(time);
        status = EnrollmentStatus.CONFIRMED;
    }

    public void reject(String reason, Instant time) {
        requirePending();
        String validReason = Objects.requireNonNull(reason, "rejection reason is required");
        Instant decisionTime = micros(time);
        rejectionReason = validReason;
        decidedAt = decisionTime;
        status = EnrollmentStatus.REJECTED;
    }

    public void complete(Instant time) {
        if (status != EnrollmentStatus.CONFIRMED) {
            throw new IllegalStateException("Only a confirmed enrollment may be completed");
        }
        completedAt = micros(time);
        status = EnrollmentStatus.COMPLETED;
    }

    public Instant getCompletedAt() { return completedAt; }

    private void requirePending() {
        if (status != EnrollmentStatus.PENDING) {
            throw new IllegalStateException("Only a pending enrollment may be decided");
        }
    }

    public UUID getLearnerId() { return learnerId; }
    public UUID getCourseId() { return courseId; }
    public EnrollmentStatus getStatus() { return status; }
    public String getRejectionReason() { return rejectionReason; }
    public Instant getRequestedAt() { return requestedAt; }
    public Instant getDecidedAt() { return decidedAt; }
}
