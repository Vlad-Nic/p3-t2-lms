package com.syskan.lms.notification.messaging;

import java.util.UUID;
import tools.jackson.databind.JsonNode;

public record LmsEvent(UUID eventId, String eventType, JsonNode payload) {

    public UUID uuid(String field) {
        return EventEnvelopeDecoder.uuid(payload, field);
    }

    public String text(String field) {
        return EventEnvelopeDecoder.text(payload, field);
    }

    public String optionalText(String field) {
        JsonNode value = payload.path(field);
        return value.isValueNode() && !value.isNull() ? value.asString() : null;
    }
}
