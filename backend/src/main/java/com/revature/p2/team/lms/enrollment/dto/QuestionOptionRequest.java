package com.revature.p2.team.lms.enrollment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record QuestionOptionRequest(

        @NotBlank(message = "Option text is required.")
        String optionText,

        @NotNull(message = "Correct-answer flag is required.")
        Boolean correct,

        @NotNull(message = "Display order is required.")
        @Positive(message = "Display order must be greater than zero.")
        Integer displayOrder

) {
}