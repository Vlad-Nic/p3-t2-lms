package com.revature.p2.team.lms.review.dto;

public record RatingSummaryResponse(Long courseId, double averageRating, long reviewCount) {
}
