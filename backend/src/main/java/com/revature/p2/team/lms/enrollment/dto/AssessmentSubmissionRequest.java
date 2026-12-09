package com.revature.p2.team.lms.enrollment.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record AssessmentSubmissionRequest(

        @NotEmpty(message = "At least one answer is required.")
        List<
                @NotNull(message = "Answer cannot be null.")
                @Valid AnswerSubmissionRequest
                > answers

) {
}