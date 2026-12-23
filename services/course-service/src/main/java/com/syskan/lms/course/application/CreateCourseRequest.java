package com.syskan.lms.course.application;

import com.syskan.lms.course.domain.CourseLevel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;

// What the caller sends to create a course. categoryId, trainerId and level may be null:
// a DRAFT can be finished later. Limit the text to fit MySQL TEXT even with four-byte characters.
public record CreateCourseRequest(
        @NotBlank @Size(max = 200) String title,
        @NotBlank @Size(max = 16000) String description,
        UUID categoryId,
        UUID trainerId,
        CourseLevel level) {
}
