package com.revature.p2.team.lms.enrollment.dto;

import com.revature.p2.team.lms.enrollment.model.AttemptAnswer;

public record AttemptAnswerResponse(

        Long id,
        Long questionId,
        Long selectedOptionId,
        int awardedPoints,
        String questionText,
        String selectedOptionText,
        Integer maxPoints

) {

    public AttemptAnswerResponse(Long id, Long questionId, Long selectedOptionId, int awardedPoints) {
        this(id, questionId, selectedOptionId, awardedPoints, null, null, null);
    }

    public static AttemptAnswerResponse from(
            AttemptAnswer answer) {

        return new AttemptAnswerResponse(
                answer.getId(),
                answer.getQuestion().getId(),
                answer.getSelectedOption().getId(),
                answer.getAwardedPoints(),
                answer.getQuestion().getQuestionText(),
                answer.getSelectedOption().getOptionText(),
                answer.getQuestion().getPoints());
    }
}
