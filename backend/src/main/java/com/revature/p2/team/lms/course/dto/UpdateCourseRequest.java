package com.revature.p2.team.lms.course.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Body of PUT /api/v1/courses/{id} (Step 19). categoryId == null keeps the current category.
public record UpdateCourseRequest(
        @NotBlank @Size(max = 200) String title,
        @NotBlank String description,
        Long categoryId) {
}
