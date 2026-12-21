package com.syskan.lms.enrollment.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "questions")
public class Question extends BaseEntity {
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "assessment_id", nullable = false, updatable = false, length = 36)
    private UUID assessmentId;

    @Column(name = "`position`", nullable = false)
    private int position;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String prompt;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private QuestionType type;

    // Raw JSON arrays (mapped as native JSON, not VARCHAR); domain payload validation comes
    // with the assessment service. No automatic conversion to arbitrary Java objects.
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "JSON")
    private String options;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "correct_answers", nullable = false, columnDefinition = "JSON")
    private String correctAnswers;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private QuestionSource source;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private QuestionStatus status;

    @Column(nullable = false)
    private int points;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    protected Question() {}

    public Question(UUID assessmentId, int position, String prompt, QuestionType type,
                    String options, String correctAnswers, QuestionSource source, int points, UUID creatorId) {
        super(creatorId);
        if (position < 1) {
            throw new IllegalArgumentException("Position must be positive");
        }
        if (points < 1) {
            throw new IllegalArgumentException("Points must be positive");
        }
        this.assessmentId = Objects.requireNonNull(assessmentId, "assessmentId is required");
        this.position = position;
        this.prompt = Objects.requireNonNull(prompt, "prompt is required");
        this.type = Objects.requireNonNull(type, "type is required");
        this.options = Objects.requireNonNull(options, "options are required");
        this.correctAnswers = Objects.requireNonNull(correctAnswers, "correct answers are required");
        this.source = Objects.requireNonNull(source, "source is required");
        this.status = source == QuestionSource.AI_DRAFT ? QuestionStatus.DRAFT : QuestionStatus.APPROVED;
        this.points = points;
    }

    // The application service checks the parent assessment and validates the complete payload.
    public void edit(int position, String prompt, QuestionType type, String options,
                     String correctAnswers, int points) {
        this.position = position;
        this.prompt = prompt;
        this.type = type;
        this.options = options;
        this.correctAnswers = correctAnswers;
        this.points = points;
        if (source == QuestionSource.AI_DRAFT) status = QuestionStatus.DRAFT;
    }

    public void approve() {
        if (source != QuestionSource.AI_DRAFT) {
            throw new IllegalStateException("Only AI questions require approval");
        }
        status = QuestionStatus.APPROVED;
    }

    public void deactivate() { active = false; }

    public UUID getAssessmentId() { return assessmentId; }
    public int getPosition() { return position; }
    public String getPrompt() { return prompt; }
    public QuestionType getType() { return type; }
    public String getOptions() { return options; }
    public String getCorrectAnswers() { return correctAnswers; }
    public QuestionSource getSource() { return source; }
    public QuestionStatus getStatus() { return status; }
    public int getPoints() { return points; }
    public boolean isActive() { return active; }
}
