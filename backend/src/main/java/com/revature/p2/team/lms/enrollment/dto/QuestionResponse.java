package com.revature.p2.team.lms.enrollment.dto;

import com.revature.p2.team.lms.enrollment.model.Question;

public record QuestionResponse(

        Long id,
        Long assessmentId,
        String questionText,
        int points,
        int displayOrder

) {

    public static QuestionResponse from(Question question) {

        return new QuestionResponse(
                question.getId(),
                question.getAssessment().getId(),
                question.getQuestionText(),
                question.getPoints(),
                question.getDisplayOrder()
        );
    }
}