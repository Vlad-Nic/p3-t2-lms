package com.syskan.lms.content.infrastructure;

import com.syskan.lms.content.domain.event.CourseCompletedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

@ExtendWith(MockitoExtension.class)
class CourseCompletedKafkaListenerTest {

    @Mock
    private ContentEventPublisher contentEventPublisher;

    private CourseCompletedKafkaListener listener;

    @BeforeEach
    void setUp() {
        listener = new CourseCompletedKafkaListener(contentEventPublisher);
    }

    @Test
    void onCourseCompleted_shouldDelegateToPublisher() {
        UUID learnerId = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        CourseCompletedEvent event = new CourseCompletedEvent(learnerId, courseId, Instant.now());

        listener.onCourseCompleted(event);

        verify(contentEventPublisher).publishCourseCompleted(event);
        verifyNoMoreInteractions(contentEventPublisher);
    }

    @Test
    void onCourseCompleted_shouldHandleNullEvent() {
        listener.onCourseCompleted(null);

        verify(contentEventPublisher).publishCourseCompleted(null);
    }
}