package com.revature.p2.team.lms.enrollment.model;

import com.revature.p2.team.lms.common.model.AuditableEntity;

import jakarta.persistence.*;

import java.util.Objects;

@Entity
@Table(
        name = "attempt_answer",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_attempt_answer_question",
                        columnNames = {
                                "attempt_id", "question_id"
                        }
                )
        }
)
public class AttemptAnswer extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "attempt_id", nullable = false)
    private AssessmentAttempt attempt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "selected_option_id", nullable = false)
    private QuestionOption selectedOption;

    @Column(name = "awarded_points", nullable = false)
    private int awardedPoints;

    protected AttemptAnswer() {
    }

    public AttemptAnswer(
            AssessmentAttempt attempt,
            Question question,
            QuestionOption selectedOption) {

        this.attempt = Objects.requireNonNull(
                attempt, "Attempt is required.");

        this.question = Objects.requireNonNull(
                question, "Question is required.");

        this.selectedOption = Objects.requireNonNull(
                selectedOption, "Selected option is required.");

        if (!sameEntity(
                question,
                selectedOption.getQuestion(),
                question.getId(),
                selectedOption.getQuestion().getId())) {

            throw new IllegalArgumentException(
                    "Selected option does not belong "
                    + "to the specified question.");
        }

        if (!sameEntity(
                attempt.getAssessment(),
                question.getAssessment(),
                attempt.getAssessment().getId(),
                question.getAssessment().getId())) {

            throw new IllegalArgumentException(
                    "Question does not belong "
                    + "to the attempted assessment.");
        }

        // Store the points awarded at submission for later result review.
        this.awardedPoints = selectedOption.isCorrect()
                ? question.getPoints()
                : 0;
    }

    private static boolean sameEntity(
            Object first,
            Object second,
            Long firstId,
            Long secondId) {

        // Match the same object or the same persisted ID, including across JPA instances.
        return first == second
                || (firstId != null
                    && firstId.equals(secondId));
    }

    public Long getId() {
        return id;
    }

    public AssessmentAttempt getAttempt() {
        return attempt;
    }

    public Question getQuestion() {
        return question;
    }

    public QuestionOption getSelectedOption() {
        return selectedOption;
    }

    public int getAwardedPoints() {
        return awardedPoints;
    }
}