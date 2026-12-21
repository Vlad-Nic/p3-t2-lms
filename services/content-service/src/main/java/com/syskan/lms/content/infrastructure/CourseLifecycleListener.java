package com.syskan.lms.content.infrastructure;

import com.syskan.lms.content.domain.CourseRef;
import com.syskan.lms.content.domain.CourseRefStatus;
import com.syskan.lms.content.domain.event.CourseArchivedEvent;
import com.syskan.lms.content.domain.event.CoursePublishedEvent;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Component
public class CourseLifecycleListener {

    private final CourseRefRepository courseRefRepository;

    public CourseLifecycleListener(CourseRefRepository courseRefRepository) {
        this.courseRefRepository = courseRefRepository;
    }

    @KafkaListener(
            topics = "${app.kafka.topics.course-published}",
            groupId = "${spring.kafka.consumer.group-id}",
            containerFactory = "coursePublishedKafkaListenerContainerFactory"
    )
    @Transactional
    public void onCoursePublished(CoursePublishedEvent event) {
        CourseRef courseRef = courseRefRepository.findById(event.getCourseId())
                .orElseGet(() -> new CourseRef(
                        event.getCourseId(),
                        CourseRefStatus.PUBLISHED,
                        timestampOrNow(event.getOccurredAt()),
                        event.getTrainerId().toString()
                ));

        courseRef.setStatus(CourseRefStatus.PUBLISHED);
        courseRef.setSyncedAt(timestampOrNow(event.getOccurredAt()));

        if (courseRef.getCreatedBy() == null) {
            courseRef.setCreatedBy(event.getTrainerId().toString());
        }

        courseRefRepository.save(courseRef);
    }

    @KafkaListener(
            topics = "${app.kafka.topics.course-archived}",
            groupId = "${spring.kafka.consumer.group-id}",
            containerFactory = "courseArchivedKafkaListenerContainerFactory"
    )
    @Transactional
    public void onCourseArchived(CourseArchivedEvent event) {
        CourseRef courseRef = courseRefRepository.findById(event.getCourseId())
                .orElseGet(() -> new CourseRef(
                        event.getCourseId(),
                        CourseRefStatus.ARCHIVED,
                        timestampOrNow(event.getOccurredAt()),
                        event.getTrainerId().toString()
                ));

        courseRef.setStatus(CourseRefStatus.ARCHIVED);
        courseRef.setSyncedAt(timestampOrNow(event.getOccurredAt()));

        if (courseRef.getCreatedBy() == null) {
            courseRef.setCreatedBy(event.getTrainerId().toString());
        }

        courseRefRepository.save(courseRef);
    }

    private Instant timestampOrNow(Instant occurredAt) {
        return occurredAt != null ? occurredAt : Instant.now();
    }
}