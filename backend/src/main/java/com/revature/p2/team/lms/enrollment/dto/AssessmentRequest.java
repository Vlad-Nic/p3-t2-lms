package com.revature.p2.team.lms.enrollment.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AssessmentRequest(

        @NotBlank(message = "Assessment title is required.")
        @Size(max = 255,
                message = "Assessment title cannot exceed 255 characters.")
        String title,

        String description,

        @NotNull(message = "Passing percentage is required.")
        @Min(value = 0,
                message = "Passing percentage cannot be less than zero.")
        @Max(value = 100,
                message = "Passing percentage cannot exceed 100.")
        Integer passingPercentage

) {
}