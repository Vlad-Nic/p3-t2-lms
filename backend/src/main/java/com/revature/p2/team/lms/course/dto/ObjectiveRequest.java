package com.revature.p2.team.lms.course.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Body of POST /api/v1/courses/{id}/objectives (Step 19). Added at the end of the list.
public record ObjectiveRequest(@NotBlank @Size(max = 1000) String text) {
}
