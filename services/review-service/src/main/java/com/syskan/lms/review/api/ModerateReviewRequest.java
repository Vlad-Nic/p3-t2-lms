package com.syskan.lms.review.api;

import com.syskan.lms.review.domain.ReviewModerationStatus;
import jakarta.validation.constraints.NotNull;

public record ModerateReviewRequest(@NotNull ReviewModerationStatus status) {
}
