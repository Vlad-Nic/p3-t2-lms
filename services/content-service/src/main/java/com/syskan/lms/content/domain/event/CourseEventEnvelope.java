package com.syskan.lms.content.domain.event;

public class CourseEventEnvelope {

    private String eventId;
    private String eventType;
    private String schemaVersion;
    private CourseEventPayload payload;

    public CourseEventEnvelope() {
    }

    public String getEventId() {
        return eventId;
    }

    public void setEventId(String eventId) {
        this.eventId = eventId;
    }

    public String getEventType() {
        return eventType;
    }

    public void setEventType(String eventType) {
        this.eventType = eventType;
    }

    public String getSchemaVersion() {
        return schemaVersion;
    }

    public void setSchemaVersion(String schemaVersion) {
        this.schemaVersion = schemaVersion;
    }

    public CourseEventPayload getPayload() {
        return payload;
    }

    public void setPayload(CourseEventPayload payload) {
        this.payload = payload;
    }
}