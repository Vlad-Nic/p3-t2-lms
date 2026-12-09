package com.revature.p2.team.lms.course.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.revature.p2.team.lms.course.enums.CourseStatus;

// Catalogue item: retain the id/title/description expected by CourseCard.
// Do not load objectives/prerequisites merely to render a catalogue card.
public record CourseSummaryResponse(
        Long id,
        String title,
        String description,
        CategoryResponse category,
        TrainerSummaryResponse trainer,
        CourseStatus status,
        @JsonProperty("isActive") boolean isActive
) {
}
