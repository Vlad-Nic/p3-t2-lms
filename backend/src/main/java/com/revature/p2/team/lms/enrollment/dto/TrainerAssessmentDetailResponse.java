package com.revature.p2.team.lms.enrollment.dto;

import java.util.List;

public record TrainerAssessmentDetailResponse(

        AssessmentResponse assessment,
        List<TrainerQuestionDetail> questions

) {

    public record TrainerQuestionDetail(

            QuestionResponse question,
            List<QuestionOptionResponse> options

    ) {
    }
}