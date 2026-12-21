package com.syskan.lms.notification.messaging;

import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

final class Events {

    static final String TRACE = "4bf92f3577b34da6a3ce929d0e0e4736";

    private Events() {
    }

    static String envelope(UUID eventId, String type, Map<String, Object> payload) {
        String fields = payload.entrySet().stream()
                .map(e -> "\"" + e.getKey() + "\":" + json(e.getValue()))
                .collect(Collectors.joining(","));
        return "{\"eventId\":\"" + eventId + "\",\"eventType\":\"" + type + "\",\"schemaVersion\":1,"
                + "\"occurredAt\":\"2026-12-20T15:30:01Z\",\"traceId\":\"" + TRACE + "\",\"payload\":{" + fields + "}}";
    }

    private static String json(Object value) {
        return value instanceof Number || value instanceof Boolean ? value.toString() : "\"" + value + "\"";
    }
}
