package com.revature.p2.team.lms.enrollment.dto;

import java.util.List;

public record AssessmentAttemptDetailResponse(

        AssessmentAttemptResponse attempt,
        List<AttemptAnswerResponse> answers

) {
}