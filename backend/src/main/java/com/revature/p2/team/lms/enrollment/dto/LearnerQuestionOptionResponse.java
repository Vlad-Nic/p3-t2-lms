package com.revature.p2.team.lms.enrollment.dto;

import com.revature.p2.team.lms.enrollment.model.QuestionOption;

// Contains the option fields shown to learners before grading. The correctness flag stays on the server.
public record LearnerQuestionOptionResponse(

        Long id,
        String optionText,
        int displayOrder

) {

    public static LearnerQuestionOptionResponse from(
            QuestionOption option) {

        return new LearnerQuestionOptionResponse(
                option.getId(),
                option.getOptionText(),
                option.getDisplayOrder()
        );
    }
}