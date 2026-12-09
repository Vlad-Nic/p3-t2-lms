package com.revature.p2.team.lms.course.dto;

import jakarta.validation.constraints.NotNull;

// Body of POST /api/v1/courses/{id}/prerequisites (Step 19):
// "this course requires course prerequisiteId".
public record PrerequisiteRequest(@NotNull Long prerequisiteId) {
}
