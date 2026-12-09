package com.revature.p2.team.lms.enrollment.model;

import com.revature.p2.team.lms.common.model.AuditableEntity;

import jakarta.persistence.*;

@Entity
@Table(name = "question_option")
public class QuestionOption extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @Column(name = "option_text", nullable = false,
            columnDefinition = "TEXT")
    private String optionText;

    @Column(name = "is_correct", nullable = false)
    private boolean isCorrect = false;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    protected QuestionOption() {
    }

    public QuestionOption(
            Question question,
            String optionText,
            boolean correct,
            int displayOrder) {

        this.question = question;
        this.optionText = optionText;
        this.isCorrect = correct;
        setDisplayOrder(displayOrder);
    }

    public Long getId() {
        return id;
    }

    public Question getQuestion() {
        return question;
    }

    public String getOptionText() {
        return optionText;
    }

    public void setOptionText(String optionText) {
        this.optionText = optionText;
    }

    public boolean isCorrect() {
        return isCorrect;
    }

    public void setCorrect(boolean correct) {
        isCorrect = correct;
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