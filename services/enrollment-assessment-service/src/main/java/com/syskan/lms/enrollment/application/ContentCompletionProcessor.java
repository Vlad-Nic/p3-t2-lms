package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.domain.Enrollment;
import com.syskan.lms.enrollment.domain.EnrollmentStatus;
import com.syskan.lms.enrollment.infrastructure.EnrollmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ContentCompletionProcessor {
    public static final String CONSUMER_NAME = "enrollment-content-completion";
    private final ProcessedEventService processed;
    private final EnrollmentRepository enrollments;
    private final EnrollmentLifecycleService lifecycle;

    public ContentCompletionProcessor(ProcessedEventService processed, EnrollmentRepository enrollments,
                                      EnrollmentLifecycleService lifecycle) {
        this.processed = processed;
        this.enrollments = enrollments;
        this.lifecycle = lifecycle;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void process(ContentCompletion event) {
        if (!processed.claim(event.eventId(), "CourseCompleted", CONSUMER_NAME, event.learnerId())) {
            return;
        }
        Enrollment enrollment = enrollments.findByLearnerCourseStatusForUpdate(
                event.learnerId(), event.courseId(), EnrollmentStatus.CONFIRMED).orElse(null);
        // Ignore unmatched, pending, rejected or already completed enrollments.
        // Do not let an old completion message complete a newer enrollment.
        if (enrollment == null || enrollment.getDecidedAt() == null
                || event.occurredAt().isBefore(enrollment.getDecidedAt())) {
            return;
        }
        lifecycle.complete(enrollment.getId(), event.occurredAt(), event.traceId());
    }
}
