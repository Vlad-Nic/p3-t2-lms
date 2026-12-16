package com.syskan.lms.review.application;

import java.util.UUID;

public record RatingSummary(UUID courseId, double averageRating, long reviewCount) {
}
