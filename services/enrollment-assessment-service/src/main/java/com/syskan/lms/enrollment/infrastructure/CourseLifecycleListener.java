package com.syskan.lms.enrollment.infrastructure;

import com.syskan.lms.enrollment.application.CourseLifecycleProcessor;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class CourseLifecycleListener {
    private final CourseLifecycleDecoder decoder;
    private final CourseLifecycleProcessor processor;

    public CourseLifecycleListener(CourseLifecycleDecoder decoder, CourseLifecycleProcessor processor) {
        this.decoder = decoder;
        this.processor = processor;
    }

    @KafkaListener(id = "enrollment-course-lifecycle", topics = CourseLifecycleDecoder.TOPIC,
            groupId = "${spring.kafka.consumer.group-id}",
            autoStartup = "${lms.messaging.course-lifecycle-enabled}")
    public void onCourseEvent(ConsumerRecord<String, String> record) {
        processor.process(decoder.decode(record));
    }
}
