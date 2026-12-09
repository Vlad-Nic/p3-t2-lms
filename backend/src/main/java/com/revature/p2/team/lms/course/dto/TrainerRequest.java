package com.revature.p2.team.lms.course.dto;

import jakarta.validation.constraints.NotNull;

// Body of PUT /api/v1/courses/{id}/trainer (Step 19, admin only).
public record TrainerRequest(@NotNull Long trainerId) {
}
