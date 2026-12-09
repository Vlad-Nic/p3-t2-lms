package com.revature.p2.team.lms.enrollment.dto;

import java.util.List;

public record LearnerAssessmentDetailResponse(

        AssessmentResponse assessment,
        List<LearnerQuestionResponse> questions

) {
}