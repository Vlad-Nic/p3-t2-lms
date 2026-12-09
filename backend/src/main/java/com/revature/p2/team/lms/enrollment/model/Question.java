package com.revature.p2.team.lms.enrollment.model;

import com.revature.p2.team.lms.common.model.AuditableEntity;

import jakarta.persistence.*;

@Entity
@Table(name = "question")
public class Question extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assessment_id", nullable = false)
    private Assessment assessment;

    @Column(name = "question_text", nullable = false,
            columnDefinition = "TEXT")
    private String questionText;

    @Column(nullable = false)
    private int points = 1;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    protected Question() {
    }

    public Question(
            Assessment assessment,
            String questionText,
            int displayOrder) {

        this.assessment = assessment;
        this.questionText = questionText;
        setDisplayOrder(displayOrder);
    }

    public Long getId() {
        return id;
    }

    public Assessment getAssessment() {
        return assessment;
    }

    public String getQuestionText() {
        return questionText;
    }

    public void setQuestionText(String questionText) {
        this.questionText = questionText;
    }

    public int getPoints() {
        return points;
    }

    public void setPoints(int points) {

        if (points <= 0) {
            throw new IllegalArgumentException(
                    "Question points must be greater than zero.");
        }

        this.points = points;
    }

    public int getDisplayOrder() {
        return displayOrder;
    }

    public void setDisplayOrder(int displayOrder) {

        if (displayOrder <= 0) {
            throw new IllegalArgumentException(
                    "Display order must be greater than zero.");
        }

        this.displayOrder = displayOrder;
    }
}