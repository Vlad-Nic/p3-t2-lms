package com.syskan.lms.enrollment.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** A scored submission. No public setters: attempt history is append-only. */
@Entity
@Table(name = "attempts")
public class AssessmentAttempt extends BaseEntity {
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "assessment_id", nullable = false, updatable = false, length = 36)
    private UUID assessmentId;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "enrollment_id", nullable = false, updatable = false, length = 36)
    private UUID enrollmentId;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "learner_id", nullable = false, updatable = false, length = 36)
    private UUID learnerId;

    @Column(nullable = false, updatable = false)
    private int score;

    @Column(name = "max_score", nullable = false, updatable = false)
    private int maxScore;

    @Column(nullable = false, updatable = false)
    private boolean passed;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, updatable = false, columnDefinition = "JSON")
    private String answers;

    @Column(name = "submitted_at", nullable = false, updatable = false)
    private Instant submittedAt;

    protected AssessmentAttempt() {
    }

    public AssessmentAttempt(
            UUID assessmentId,
            UUID enrollmentId,
            UUID learnerId,
            int score,
            int maxScore,
            int passMark,
            String answers,
            Instant submittedAt) {

        super(learnerId);

        if (maxScore <= 0 || score < 0 || score > maxScore) {
            throw new IllegalArgumentException("Invalid assessment score");
        }

        if (passMark < 0 || passMark > 100) {
            throw new IllegalArgumentException("Pass mark must be between 0 and 100");
        }

        this.assessmentId = Objects.requireNonNull(assessmentId, "assessmentId is required");
        this.enrollmentId = Objects.requireNonNull(enrollmentId, "enrollmentId is required");

        this.learnerId = learnerId;
        this.score = score;
        this.maxScore = maxScore;

        // Calculate pass/fail without floating-point rounding
        // or integer overflow.
        this.passed = (long) score * 100 >= (long) maxScore * passMark;

        this.answers = Objects.requireNonNull(answers, "answers are required");

        this.submittedAt = micros(submittedAt);
    }

    public UUID getAssessmentId() {
        return assessmentId;
    }

    public UUID getEnrollmentId() {
        return enrollmentId;
    }

    public UUID getLearnerId() {
        return learnerId;
    }

    public int getScore() {
        return score;
    }

    public int getMaxScore() {
        return maxScore;
    }

    public boolean isPassed() {
        return passed;
    }

    public String getAnswers() {
        return answers;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }
}
