package com.revature.p2.team.lms.enrollment.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record AnswerSubmissionRequest(

        @NotNull(message = "Question ID is required.")
        @Positive(message = "Question ID must be greater than zero.")
        Long questionId,

        @NotNull(message = "Selected option ID is required.")
        @Positive(message = "Selected option ID must be greater than zero.")
        Long selectedOptionId

) {
}