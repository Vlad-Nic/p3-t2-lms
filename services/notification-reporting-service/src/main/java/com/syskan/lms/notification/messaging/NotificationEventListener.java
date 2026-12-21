package com.syskan.lms.notification.messaging;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class NotificationEventListener {

    public static final String LISTENER_ID = "notification-events";

    private final EventEnvelopeDecoder decoder;
    private final NotificationProjector projector;

    public NotificationEventListener(EventEnvelopeDecoder decoder, NotificationProjector projector) {
        this.decoder = decoder;
        this.projector = projector;
    }

    @KafkaListener(id = LISTENER_ID, groupId = "${spring.kafka.consumer.group-id}",
            topics = {EventEnvelopeDecoder.ENROLLMENT_EVENTS, EventEnvelopeDecoder.ASSESSMENT_EVENTS,
                    EventEnvelopeDecoder.COURSE_EVENTS, EventEnvelopeDecoder.REVIEW_EVENTS},
            autoStartup = "${lms.messaging.events-enabled}")
    public void onEvent(ConsumerRecord<String, String> record) {
        decoder.decode(record).ifPresent(projector::apply);
    }
}
