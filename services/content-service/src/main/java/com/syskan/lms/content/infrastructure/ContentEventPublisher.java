package com.syskan.lms.content.infrastructure;

import com.syskan.lms.content.config.KafkaTopicsProperties;
import com.syskan.lms.content.domain.event.CourseCompletedEvent;
import com.syskan.lms.content.domain.event.LessonAddedEvent;
import com.syskan.lms.content.domain.event.ModuleCreatedEvent;
import com.syskan.lms.content.domain.event.ProgressUpdatedEvent;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class ContentEventPublisher {

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final KafkaTopicsProperties topics;

    public ContentEventPublisher(KafkaTemplate<String, Object> kafkaTemplate, KafkaTopicsProperties topics) {
        this.kafkaTemplate = kafkaTemplate;
        this.topics = topics;
    }

    public void publishModuleCreated(ModuleCreatedEvent event) {
        kafkaTemplate.send(topics.getModuleCreated(), event.getCourseId().toString(), event);
    }

    public void publishLessonAdded(LessonAddedEvent event) {
        kafkaTemplate.send(topics.getLessonAdded(), event.getModuleId().toString(), event);
    }

    public void publishProgressUpdated(ProgressUpdatedEvent event) {
        kafkaTemplate.send(topics.getProgressUpdated(), event.getLearnerId().toString(), event);
    }

    public void publishLessonCompleted(ProgressUpdatedEvent event) {
        kafkaTemplate.send(topics.getLessonCompleted(), event.getLearnerId().toString(), event);
    }

    public void publishCourseCompleted(CourseCompletedEvent event) {
        kafkaTemplate.send(topics.getCourseCompleted(), event.getLearnerId().toString(), event);
    }
}