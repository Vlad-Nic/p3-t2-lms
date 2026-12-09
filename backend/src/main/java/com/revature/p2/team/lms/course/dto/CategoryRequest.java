package com.revature.p2.team.lms.course.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Body of POST and PUT /api/v1/categories (Step 19, admin only).
public record CategoryRequest(
        @NotBlank @Size(max = 100) String name,
        @Size(max = 1000) String description) {
}
