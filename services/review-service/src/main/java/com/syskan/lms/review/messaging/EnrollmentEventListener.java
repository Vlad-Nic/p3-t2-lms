package com.syskan.lms.review.messaging;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class EnrollmentEventListener {

    public static final String LISTENER_ID = "review-enrollment-events";

    private final EnrollmentEventDecoder decoder;
    private final EligibilityProjector projector;

    public EnrollmentEventListener(EnrollmentEventDecoder decoder, EligibilityProjector projector) {
        this.decoder = decoder;
        this.projector = projector;
    }

    @KafkaListener(id = LISTENER_ID, topics = EnrollmentEventDecoder.TOPIC,
            groupId = "${spring.kafka.consumer.group-id}",
            autoStartup = "${lms.messaging.enrollment-events-enabled}")
    public void onEvent(ConsumerRecord<String, String> record) {
        decoder.decode(record).ifPresent(projector::apply);
    }
}
