package com.revature.p2.team.lms.enrollment.dto;

import com.revature.p2.team.lms.enrollment.model.QuestionOption;

public record QuestionOptionResponse(

        Long id,
        Long questionId,
        String optionText,
        boolean correct,
        int displayOrder

) {

    public static QuestionOptionResponse from(QuestionOption option) {

        return new QuestionOptionResponse(
                option.getId(),
                option.getQuestion().getId(),
                option.getOptionText(),
                option.isCorrect(),
                option.getDisplayOrder()
        );
    }
}