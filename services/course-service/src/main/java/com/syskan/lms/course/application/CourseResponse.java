package com.syskan.lms.course.application;

import com.syskan.lms.course.domain.Category;
import com.syskan.lms.course.domain.Course;
import com.syskan.lms.course.domain.CourseLevel;
import com.syskan.lms.course.domain.CourseStatus;
import java.time.LocalDateTime;
import java.util.UUID;

// What the service hands back: plain values, no JPA entity.
// from() must run INSIDE the service's @Transactional method, because it reads the LAZY
// category; after the transaction ends (open-in-view is off) that would throw
// LazyInitializationException (review request).
public record CourseResponse(
        UUID id,
        String title,
        String description,
        UUID categoryId,
        String categoryName,
        UUID trainerId,
        CourseStatus status,
        CourseLevel level,
        LocalDateTime publishedAt,
        Long version) {

    public static CourseResponse from(Course course) {
        Category category = course.getCategory();
        return new CourseResponse(
                course.getId(),
                course.getTitle(),
                course.getDescription(),
                category == null ? null : category.getId(),
                category == null ? null : category.getName(),
                course.getTrainerId(),
                course.getStatus(),
                course.getLevel(),
                course.getPublishedAt(),
                course.getVersion());
    }
}
