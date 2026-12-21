package com.syskan.lms.enrollment.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CourseLifecycleProcessor {
    public static final String CONSUMER_NAME = "enrollment-course-lifecycle";
    private final ProcessedEventService processed;
    private final EnrollmentSagaService sagas;

    public CourseLifecycleProcessor(ProcessedEventService processed, EnrollmentSagaService sagas) {
        this.processed = processed;
        this.sagas = sagas;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void process(CourseLifecycleNotice notice) {
        // CoursePublished is on the same topic but has no enrollment mutation.
        // Archive is terminal and cannot be undone by a delayed publish event.
        if ("CourseArchived".equals(notice.eventType())
                && processed.claimSystem(notice.eventId(), notice.eventType(), CONSUMER_NAME)) {
            sagas.archive(notice.courseId(), notice.occurredAt(), notice.traceId());
        }
    }
}
