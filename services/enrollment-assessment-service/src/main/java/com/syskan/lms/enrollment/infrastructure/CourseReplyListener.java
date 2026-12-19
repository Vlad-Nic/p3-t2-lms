package com.syskan.lms.enrollment.infrastructure;

import com.syskan.lms.enrollment.application.CourseReplyHandler;
import com.syskan.lms.enrollment.application.CourseReplyProcessor;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class CourseReplyListener {
    private final CourseReplyDecoder decoder;
    private final CourseReplyProcessor processor;
    private final CourseReplyHandler handler;

    public CourseReplyListener(CourseReplyDecoder decoder, CourseReplyProcessor processor,
                               Optional<CourseReplyHandler> handler,
                               @Value("${lms.messaging.course-replies-enabled}") boolean enabled) {
        this.decoder = decoder;
        this.processor = processor;
        this.handler = handler.orElse(null);
        if (enabled && this.handler == null) {
            throw new IllegalStateException("Course reply listener requires a saga handler");
        }
    }

    // The real saga handler arrives in the next PR; no placeholder may acknowledge real replies.
    @KafkaListener(id = "enrollment-course-replies", topics = CourseReplyDecoder.TOPIC,
            groupId = "${spring.kafka.consumer.group-id}",
            autoStartup = "${lms.messaging.course-replies-enabled}")
    public void onReply(ConsumerRecord<String, String> record) {
        if (handler == null) {
            throw new IllegalStateException("Course reply listener requires a saga handler");
        }
        processor.process(decoder.decode(record), handler);
    }
}
