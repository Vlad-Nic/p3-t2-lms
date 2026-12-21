package com.syskan.lms.review.messaging;

import com.syskan.lms.review.domain.EligibilityProjection;
import com.syskan.lms.review.infrastructure.EligibilityProjectionRepository;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EligibilityProjector {

    static final String CONSUMER = "review-eligibility";

    private static final Logger log = LoggerFactory.getLogger(EligibilityProjector.class);

    private final ProcessedEventStore processed;
    private final EligibilityProjectionRepository projections;

    public EligibilityProjector(ProcessedEventStore processed, EligibilityProjectionRepository projections) {
        this.processed = processed;
        this.projections = projections;
    }

    @Transactional
    public boolean apply(EnrollmentCompleted event) {
        if (!processed.claim(event.eventId(), CONSUMER)) {
            log.info("Skipping duplicate EnrollmentCompleted eventId={}", event.eventId());
            return false;
        }
        if (projections.existsByEnrollmentId(event.enrollmentId())) {
            log.info("Eligibility already recorded for enrollmentId={}", event.enrollmentId());
            return false;
        }
        projections.save(new EligibilityProjection(event.enrollmentId(), event.learnerId(), event.courseId(),
                event.completedAt().truncatedTo(ChronoUnit.MICROS)));
        log.info("Recorded review eligibility enrollmentId={} courseId={}", event.enrollmentId(), event.courseId());
        return true;
    }
}
