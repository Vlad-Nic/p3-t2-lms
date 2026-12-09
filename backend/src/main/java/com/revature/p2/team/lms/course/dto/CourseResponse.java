package com.revature.p2.team.lms.course.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.revature.p2.team.lms.course.enums.CourseStatus;
import java.time.Instant;
import java.util.List;

// Detail response matching the Module 2 frontend contract, not a JPA entity.
// A permitted draft may have no assigned category/trainer and empty child lists.
// The application service must authorize and map the course before constructing it.
public record CourseResponse(
        Long id,
        String title,
        String description,
        CategoryResponse category,
        TrainerSummaryResponse trainer,
        List<CourseObjectiveResponse> objectives,
        List<CoursePrerequisiteResponse> prerequisites,
        CourseStatus status,
        @JsonProperty("isActive") boolean isActive,
        @JsonFormat(shape = JsonFormat.Shape.STRING) Instant createdAt,
        @JsonFormat(shape = JsonFormat.Shape.STRING) Instant modifiedAt
) {
    public CourseResponse {
        // Keep supplied order and reject null collections/elements explicitly.
        // Defensive copies prevent later list changes from changing this response.
        objectives = List.copyOf(objectives);
        prerequisites = List.copyOf(prerequisites);
    }
}

