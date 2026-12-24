package com.syskan.lms.course.application;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Body of POST and PUT /api/v1/categories. Limits match the categories table.
public record CategoryRequest(
        @NotBlank @Size(max = 100) String name,
        @Size(max = 1000) String description) {
}
