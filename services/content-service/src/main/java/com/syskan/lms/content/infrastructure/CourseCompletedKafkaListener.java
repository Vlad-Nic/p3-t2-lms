package com.syskan.lms.content.infrastructure;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.syskan.lms.content.domain.event.CourseCompletedEvent;

@Component
public class CourseCompletedKafkaListener {

    private final ContentEventPublisher contentEventPublisher;

    public CourseCompletedKafkaListener(ContentEventPublisher contentEventPublisher) {
        this.contentEventPublisher = contentEventPublisher;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCourseCompleted(CourseCompletedEvent event) {
        contentEventPublisher.publishCourseCompleted(event);
    }
}