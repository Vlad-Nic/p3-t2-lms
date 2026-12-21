package com.syskan.lms.enrollment.application;

import java.util.Map;
import java.util.UUID;

/** Wire format version 1. occurredAt is an ISO-8601 UTC timestamp. */
public record EventEnvelope(
        UUID eventId,
        String eventType,
        int schemaVersion,
        String occurredAt,
        String traceId,
        Map<String, ?> payload
) {}
