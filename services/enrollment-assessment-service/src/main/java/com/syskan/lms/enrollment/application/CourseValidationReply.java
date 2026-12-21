package com.syskan.lms.enrollment.application;

import java.time.Instant;
import java.util.UUID;

/** Validated MSG-001 reply; reason is required for CourseRejected only. */
public record CourseValidationReply(UUID eventId, MessagingEventType eventType,
                                    Instant occurredAt, String traceId, UUID sagaId,
                                    UUID enrollmentId, UUID courseId, String reason) {}
