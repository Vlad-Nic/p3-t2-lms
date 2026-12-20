package com.syskan.lms.enrollment.application;

import java.time.Instant;
import java.util.UUID;

/** Validated content-service completion notification. */
public record ContentCompletion(UUID eventId, UUID learnerId, UUID courseId,
                                Instant occurredAt, String traceId) {}
