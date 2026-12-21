package com.syskan.lms.content.infrastructure;

import com.syskan.lms.content.config.KafkaTopicsProperties;
import com.syskan.lms.content.domain.event.CourseCompletedEvent;
import com.syskan.lms.content.domain.event.LessonAddedEvent;
import com.syskan.lms.content.domain.event.ModuleCreatedEvent;
import com.syskan.lms.content.domain.event.ProgressUpdatedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ContentEventPublisherTest {

    @Mock
    private KafkaTemplate<String, Object> kafkaTemplate;

    @Mock
    private KafkaTopicsProperties topics;

    private ContentEventPublisher publisher;

    @BeforeEach
    void setUp() {
        publisher = new ContentEventPublisher(kafkaTemplate, topics);
    }

    @Test
    void testPublishModuleCreated() {
        UUID moduleId = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        ModuleCreatedEvent event = new ModuleCreatedEvent(
                moduleId, courseId, "Module Title", 1, UUID.randomUUID(), Instant.now());
        when(topics.getModuleCreated()).thenReturn("module-created-topic");

        publisher.publishModuleCreated(event);

        verify(kafkaTemplate).send(eq("module-created-topic"), eq(courseId.toString()), eq(event));
    }

    @Test
    void testPublishLessonAdded() {
        UUID lessonId = UUID.randomUUID();
        UUID moduleId = UUID.randomUUID();
        LessonAddedEvent event = new LessonAddedEvent(
                lessonId, moduleId, "Lesson Title", 1, true, UUID.randomUUID(), Instant.now());
        when(topics.getLessonAdded()).thenReturn("lesson-added-topic");

        publisher.publishLessonAdded(event);

        verify(kafkaTemplate).send(eq("lesson-added-topic"), eq(moduleId.toString()), eq(event));
    }

    @Test
    void testPublishProgressUpdated() {
        UUID learnerId = UUID.randomUUID();
        ProgressUpdatedEvent event = new ProgressUpdatedEvent(
                learnerId, UUID.randomUUID(), UUID.randomUUID(), 50, "IN_PROGRESS", Instant.now());
        when(topics.getProgressUpdated()).thenReturn("progress-updated-topic");

        publisher.publishProgressUpdated(event);

        verify(kafkaTemplate).send(eq("progress-updated-topic"), eq(learnerId.toString()), eq(event));
    }

    @Test
    void testPublishLessonCompleted() {
        UUID learnerId = UUID.randomUUID();
        ProgressUpdatedEvent event = new ProgressUpdatedEvent(
                learnerId, UUID.randomUUID(), UUID.randomUUID(), 100, "COMPLETED", Instant.now());
        when(topics.getLessonCompleted()).thenReturn("lesson-completed-topic");

        publisher.publishLessonCompleted(event);

        verify(kafkaTemplate).send(eq("lesson-completed-topic"), eq(learnerId.toString()), eq(event));
    }

    @Test
    void testPublishCourseCompleted() {
        UUID learnerId = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        CourseCompletedEvent event = new CourseCompletedEvent(
                learnerId, courseId, Instant.now());
        when(topics.getCourseCompleted()).thenReturn("course-completed-topic");

        publisher.publishCourseCompleted(event);

        verify(kafkaTemplate).send(eq("course-completed-topic"), eq(learnerId.toString()), eq(event));
    }

    @Test
    void testPublishModuleCreatedWithArgumentCaptor() {
        UUID moduleId = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        ModuleCreatedEvent event = new ModuleCreatedEvent(
                moduleId, courseId, "Module Title", 1, UUID.randomUUID(), Instant.now());
        when(topics.getModuleCreated()).thenReturn("module-created-topic");

        publisher.publishModuleCreated(event);

        ArgumentCaptor<String> topicCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object> valueCaptor = ArgumentCaptor.forClass(Object.class);

        verify(kafkaTemplate).send(topicCaptor.capture(), keyCaptor.capture(), valueCaptor.capture());

        assertEquals("module-created-topic", topicCaptor.getValue());
        assertEquals(courseId.toString(), keyCaptor.getValue());
        assertSame(event, valueCaptor.getValue());
    }

    @Test
    void testPublishLessonAddedWithArgumentCaptor() {
        UUID lessonId = UUID.randomUUID();
        UUID moduleId = UUID.randomUUID();
        LessonAddedEvent event = new LessonAddedEvent(
                lessonId, moduleId, "Lesson Title", 1, true, UUID.randomUUID(), Instant.now());
        when(topics.getLessonAdded()).thenReturn("lesson-added-topic");

        publisher.publishLessonAdded(event);

        ArgumentCaptor<String> topicCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object> valueCaptor = ArgumentCaptor.forClass(Object.class);

        verify(kafkaTemplate).send(topicCaptor.capture(), keyCaptor.capture(), valueCaptor.capture());

        assertEquals("lesson-added-topic", topicCaptor.getValue());
        assertEquals(moduleId.toString(), keyCaptor.getValue());
        assertSame(event, valueCaptor.getValue());
    }

    @Test
    void testPublishProgressUpdatedWithArgumentCaptor() {
        UUID learnerId = UUID.randomUUID();
        ProgressUpdatedEvent event = new ProgressUpdatedEvent(
                learnerId, UUID.randomUUID(), UUID.randomUUID(), 50, "IN_PROGRESS", Instant.now());
        when(topics.getProgressUpdated()).thenReturn("progress-updated-topic");

        publisher.publishProgressUpdated(event);

        ArgumentCaptor<String> topicCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object> valueCaptor = ArgumentCaptor.forClass(Object.class);

        verify(kafkaTemplate).send(topicCaptor.capture(), keyCaptor.capture(), valueCaptor.capture());

        assertEquals("progress-updated-topic", topicCaptor.getValue());
        assertEquals(learnerId.toString(), keyCaptor.getValue());
        assertSame(event, valueCaptor.getValue());
    }

    @Test
    void testPublishLessonCompletedWithArgumentCaptor() {
        UUID learnerId = UUID.randomUUID();
        ProgressUpdatedEvent event = new ProgressUpdatedEvent(
                learnerId, UUID.randomUUID(), UUID.randomUUID(), 100, "COMPLETED", Instant.now());
        when(topics.getLessonCompleted()).thenReturn("lesson-completed-topic");

        publisher.publishLessonCompleted(event);

        ArgumentCaptor<String> topicCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object> valueCaptor = ArgumentCaptor.forClass(Object.class);

        verify(kafkaTemplate).send(topicCaptor.capture(), keyCaptor.capture(), valueCaptor.capture());

        assertEquals("lesson-completed-topic", topicCaptor.getValue());
        assertEquals(learnerId.toString(), keyCaptor.getValue());
        assertSame(event, valueCaptor.getValue());
    }

    @Test
    void testPublishCourseCompletedWithArgumentCaptor() {
        UUID learnerId = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        CourseCompletedEvent event = new CourseCompletedEvent(
                learnerId, courseId, Instant.now());
        when(topics.getCourseCompleted()).thenReturn("course-completed-topic");

        publisher.publishCourseCompleted(event);

        ArgumentCaptor<String> topicCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object> valueCaptor = ArgumentCaptor.forClass(Object.class);

        verify(kafkaTemplate).send(topicCaptor.capture(), keyCaptor.capture(), valueCaptor.capture());

        assertEquals("course-completed-topic", topicCaptor.getValue());
        assertEquals(learnerId.toString(), keyCaptor.getValue());
        assertSame(event, valueCaptor.getValue());
    }
}