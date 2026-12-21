package com.syskan.lms.course.infrastructure;

import com.syskan.lms.course.application.ValidateCourseHandler;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

// Consumes ValidateCourse commands from enrollment-assessment-service and immediately relays the outbox reply.
@Component
public class ValidateCourseListener {
    private final ValidateCourseHandler handler;
    private final OutboxRelay relay;

    public ValidateCourseListener(ValidateCourseHandler handler, OutboxRelay relay) {
        this.handler = handler;
        this.relay = relay;
    }

    @KafkaListener(
            topics = "${lms.messaging.topics.enrollment-commands:lms.saga.enrollment.commands}",
            groupId = "${spring.kafka.consumer.group-id:course-service}",
            autoStartup = "${lms.messaging.kafka.listener-enabled:false}")
    public void onCommand(ConsumerRecord<String, String> record) {
        handler.handle(record.value(), record.key());
        relay.publishPending();
    }
}
