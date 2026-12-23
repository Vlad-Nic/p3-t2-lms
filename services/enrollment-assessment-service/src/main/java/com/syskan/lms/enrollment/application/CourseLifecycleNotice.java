package com.syskan.lms.enrollment.application;

import java.time.Instant;
import java.util.UUID;

/** Course-service messaging envelope (proposed; confirm with Module 2). */
public record CourseLifecycleNotice(UUID eventId, String eventType, UUID courseId,
                                    Instant occurredAt, String traceId) {}
