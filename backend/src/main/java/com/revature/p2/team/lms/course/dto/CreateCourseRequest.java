package com.revature.p2.team.lms.course.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

// Body of POST /api/v1/courses (Step 19). Only title and description are required.
// trainerId: an admin may choose the trainer; a trainer is always set to themselves.
// objectives: optional starting list, saved in the order given.
public record CreateCourseRequest(
        @NotBlank @Size(max = 200) String title,
        @NotBlank String description,
        Long categoryId,
        Long trainerId,
        List<@NotBlank @Size(max = 1000) String> objectives) {
}
