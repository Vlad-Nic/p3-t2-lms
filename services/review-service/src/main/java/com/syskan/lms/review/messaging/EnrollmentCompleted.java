package com.syskan.lms.review.messaging;

import java.time.Instant;
import java.util.UUID;

public record EnrollmentCompleted(
        UUID eventId,
        UUID enrollmentId,
        UUID learnerId,
        UUID courseId,
        Instant completedAt,
        String traceId
) {
}
