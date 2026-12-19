package com.syskan.lms.enrollment.application;

/** MSG-001 wire names, topics and partition-key payload fields. */
public enum MessagingEventType {
    VALIDATE_COURSE("ValidateCourse", "lms.saga.enrollment.commands", "enrollmentId"),
    COURSE_VALIDATED("CourseValidated", "lms.saga.enrollment.replies", "enrollmentId"),
    COURSE_REJECTED("CourseRejected", "lms.saga.enrollment.replies", "enrollmentId"),
    ENROLLMENT_REQUESTED("EnrollmentRequested", "lms.enrollment.events", "learnerId"),
    ENROLLMENT_CONFIRMED("EnrollmentConfirmed", "lms.enrollment.events", "learnerId"),
    ENROLLMENT_REJECTED("EnrollmentRejected", "lms.enrollment.events", "learnerId"),
    ENROLLMENT_COMPLETED("EnrollmentCompleted", "lms.enrollment.events", "learnerId"),
    ASSESSMENT_GRADED("AssessmentGraded", "lms.assessment.events", "learnerId");

    private final String eventType;
    private final String topic;
    private final String keyField;

    MessagingEventType(String eventType, String topic, String keyField) {
        this.eventType = eventType;
        this.topic = topic;
        this.keyField = keyField;
    }

    public String eventType() { return eventType; }
    public String topic() { return topic; }
    public String keyField() { return keyField; }
}
