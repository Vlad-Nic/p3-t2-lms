package com.syskan.lms.course.application;

import com.syskan.lms.course.domain.CourseLevel;
import java.util.UUID;

// What the caller sends to create a course. categoryId, trainerId and level may be null:
// a DRAFT can be finished later. Input validation (@NotBlank, sizes) is added with the REST step.
public record CreateCourseRequest(
        String title,
        String description,
        UUID categoryId,
        UUID trainerId,
        CourseLevel level) {
}
