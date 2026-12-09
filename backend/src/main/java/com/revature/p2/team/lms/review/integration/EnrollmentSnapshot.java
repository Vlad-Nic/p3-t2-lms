package com.revature.p2.team.lms.review.integration;

public record EnrollmentSnapshot(Long enrollmentId, Long courseId, Long learnerId, boolean completed) {
}
