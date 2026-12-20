package com.syskan.lms.enrollment.application;

/**
 * Saga workflow port. Implement with local database operations in the caller's
 * transaction; do not independently commit or acknowledge the Kafka record.
 */
@FunctionalInterface
public interface CourseReplyHandler {
    void handle(CourseValidationReply reply);
}
