package com.syskan.lms.course.application;

import com.syskan.lms.course.domain.CourseLevel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.UUID;

// PUT replaces editable fields only. The client sends the version it last read.
public record UpdateCourseRequest(
        @NotBlank @Size(max = 200) String title,
        @NotBlank @Size(max = 16000) String description,
        UUID categoryId,
        CourseLevel level,
        @NotNull @PositiveOrZero Long version) {
}
