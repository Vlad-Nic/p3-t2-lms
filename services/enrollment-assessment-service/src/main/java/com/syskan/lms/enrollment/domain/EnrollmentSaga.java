package com.syskan.lms.enrollment.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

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

    protected EnrollmentSaga() {}

    public EnrollmentSaga(UUID learnerId, UUID enrollmentId) {
        super(learnerId);
        this.enrollmentId = Objects.requireNonNull(enrollmentId, "enrollmentId is required");
    }

    public void complete() {
        requireValidating();
        status = SagaStatus.COMPLETED;
    }

    public void compensate() {
        requireValidating();
        status = SagaStatus.COMPENSATED;
    }

    private void requireValidating() {
        if (status != SagaStatus.VALIDATING) {
            throw new IllegalStateException("Only a validating saga can be decided");
        }
    }

    public UUID getEnrollmentId() { return enrollmentId; }
    public SagaStatus getStatus() { return status; }
    public String getStep() { return step; }
}
