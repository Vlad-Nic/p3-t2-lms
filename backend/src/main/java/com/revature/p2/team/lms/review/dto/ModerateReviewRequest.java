package com.revature.p2.team.lms.review.dto;

import com.revature.p2.team.lms.review.enums.ReviewModerationStatus;

import jakarta.validation.constraints.NotNull;

public record ModerateReviewRequest(@NotNull ReviewModerationStatus status) {
}
