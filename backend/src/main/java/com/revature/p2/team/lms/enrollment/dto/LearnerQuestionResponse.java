package com.revature.p2.team.lms.enrollment.dto;

import com.revature.p2.team.lms.enrollment.model.Question;
import com.revature.p2.team.lms.enrollment.model.QuestionOption;

import java.util.List;

public record LearnerQuestionResponse(

        Long id,
        String questionText,
        int points,
        int displayOrder,
        List<LearnerQuestionOptionResponse> options

) {

    public static LearnerQuestionResponse from(
            Question question,
            List<QuestionOption> options) {

        return new LearnerQuestionResponse(
                question.getId(),
                question.getQuestionText(),
                question.getPoints(),
                question.getDisplayOrder(),
                options.stream()
                        .map(LearnerQuestionOptionResponse::from)
                        .toList()
        );
    }
}