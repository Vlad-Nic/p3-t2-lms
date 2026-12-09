package com.revature.p2.team.lms.enrollment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record QuestionRequest(

        @NotBlank(message = "Question text is required.")
        String questionText,

        @NotNull(message = "Question points are required.")
        @Positive(message = "Question points must be greater than zero.")
        Integer points,

        @NotNull(message = "Display order is required.")
        @Positive(message = "Display order must be greater than zero.")
        Integer displayOrder

) {
}