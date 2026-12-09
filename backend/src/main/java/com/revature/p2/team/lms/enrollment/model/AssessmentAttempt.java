package com.revature.p2.team.lms.enrollment.model;

import com.revature.p2.team.lms.common.model.AuditableEntity;

import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.Objects;

@Entity
@Table(name = "assessment_attempt")
public class AssessmentAttempt extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assessment_id", nullable = false)
    private Assessment assessment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "enrollment_id", nullable = false)
    private Enrollment enrollment;

    @Column(nullable = false)
    private int score;

    @Column(name = "max_score", nullable = false)
    private int maxScore;

    @Column(nullable = false)
    private boolean passed;

    @Column(name = "submitted_at", nullable = false,
            updatable = false)
    private LocalDateTime submittedAt;

    protected AssessmentAttempt() {
    }

    public AssessmentAttempt(
            Assessment assessment,
            Enrollment enrollment,
            int score,
            int maxScore) {

        this.assessment = Objects.requireNonNull(
                assessment, "Assessment is required.");

        this.enrollment = Objects.requireNonNull(
                enrollment, "Enrollment is required.");

        if (!Objects.equals(
                assessment.getCourseId(),
                enrollment.getCourseId())) {

            throw new IllegalArgumentException(
                    "Assessment and enrollment must belong "
                    + "to the same course.");
        }

        if (maxScore <= 0) {
            throw new IllegalArgumentException(
                    "Maximum score must be greater than zero.");
        }

        if (score < 0 || score > maxScore) {
            throw new IllegalArgumentException(
                    "Score must be between zero "
                    + "and the maximum score.");
        }

        this.score = score;
        this.maxScore = maxScore;

        // Cross-multiply using longs to compare against the passing threshold without rounding.
        this.passed =
                (long) score * 100
                >= (long) maxScore
                * assessment.getPassingPercentage();

        this.submittedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Assessment getAssessment() {
        return assessment;
    }

    public Enrollment getEnrollment() {
        return enrollment;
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

    public double getPercentage() {
        return (double) score / maxScore * 100;
    }

    public LocalDateTime getSubmittedAt() {
        return submittedAt;
    }
}