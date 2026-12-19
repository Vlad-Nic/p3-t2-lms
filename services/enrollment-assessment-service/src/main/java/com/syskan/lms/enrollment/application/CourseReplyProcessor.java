package com.syskan.lms.enrollment.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CourseReplyProcessor {
    public static final String CONSUMER_NAME = "enrollment-saga-replies";
    private final ProcessedEventService processed;

    public CourseReplyProcessor(ProcessedEventService processed) {
        this.processed = processed;
    }

    /**
     * The deduplication claim and workflow operation share one transaction.
     * A listener exception (including a deadlock at claim or commit) escapes
     * to the Kafka error handler, which redelivers into a fresh transaction.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void process(CourseValidationReply reply, CourseReplyHandler handler) {
        if (processed.claimSystem(reply.eventId(), reply.eventType().eventType(), CONSUMER_NAME)) {
            handler.handle(reply);
        }
    }
}
