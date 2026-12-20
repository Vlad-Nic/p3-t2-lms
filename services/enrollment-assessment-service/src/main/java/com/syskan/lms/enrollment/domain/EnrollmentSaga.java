package com.syskan.lms.enrollment.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** A durable saga for the single course-validation step. */
@Entity
@Table(name = "saga_state")
public class EnrollmentSaga extends BaseEntity {
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "enrollment_id", nullable = false, updatable = false, length = 36)
    private UUID enrollmentId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private SagaStatus status = SagaStatus.VALIDATING;

    @Column(nullable = false, updatable = false, length = 30)
    private String step = "VALIDATE_COURSE";

    @Column(name = "deadline_at", nullable = false, updatable = false)
    private Instant deadlineAt;

    @Column(name = "trace_id", nullable = false, updatable = false, length = 255)
    private String traceId;

    protected EnrollmentSaga() {}

    public EnrollmentSaga(UUID learnerId, UUID enrollmentId, Instant deadlineAt, String traceId) {
        super(learnerId);
        this.enrollmentId = Objects.requireNonNull(enrollmentId, "enrollmentId is required");
        this.deadlineAt = micros(deadlineAt);
        this.traceId = Objects.requireNonNull(traceId, "traceId is required");
        if (traceId.isBlank() || traceId.length() > 255) {
            throw new IllegalArgumentException("traceId must be nonblank and at most 255 characters");
        }
    }

    public void complete() {
        requireValidating();
        status = SagaStatus.COMPLETED;
    }

    public void compensate() {
        requireValidating();
        status = SagaStatus.COMPENSATED;
    }

    public void fail() {
        requireValidating();
        status = SagaStatus.FAILED;
    }

    public boolean deadlineReached(Instant now) {
        return !deadlineAt.isAfter(now);
    }

    public Instant getDeadlineAt() { return deadlineAt; }
    public String getTraceId() { return traceId; }

    private void requireValidating() {
        if (status != SagaStatus.VALIDATING) {
            throw new IllegalStateException("Only a validating saga can be decided");
        }
    }

    public UUID getEnrollmentId() { return enrollmentId; }
    public SagaStatus getStatus() { return status; }
    public String getStep() { return step; }
}
