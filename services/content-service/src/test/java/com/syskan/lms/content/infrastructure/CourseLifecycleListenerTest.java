package com.syskan.lms.content.infrastructure;

import com.syskan.lms.content.domain.CourseRef;
import com.syskan.lms.content.domain.CourseRefStatus;
import com.syskan.lms.content.domain.event.CourseArchivedEvent;
import com.syskan.lms.content.domain.event.CoursePublishedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CourseLifecycleListenerTest {

    @Mock
    private CourseRefRepository courseRefRepository;

    private CourseLifecycleListener listener;

    private UUID courseId;
    private UUID trainerId;
    private Instant occurredAt;

    @BeforeEach
    void setUp() {
        listener = new CourseLifecycleListener(courseRefRepository);
        courseId = UUID.randomUUID();
        trainerId = UUID.randomUUID();
        occurredAt = Instant.parse("2025-01-15T10:30:00Z");
    }

    // --------------------------------------------------
    // Helper builders
    // --------------------------------------------------

    private CoursePublishedEvent publishedEvent(Instant when) {
        CoursePublishedEvent event = mock(CoursePublishedEvent.class);

        when(event.getCourseId()).thenReturn(courseId);
        lenient().when(event.getTrainerId()).thenReturn(trainerId);
        when(event.getOccurredAt()).thenReturn(when);

        return event;
    }

    private CourseArchivedEvent archivedEvent(Instant when) {
        CourseArchivedEvent event = mock(CourseArchivedEvent.class);

        when(event.getCourseId()).thenReturn(courseId);
        lenient().when(event.getTrainerId()).thenReturn(trainerId);
        when(event.getOccurredAt()).thenReturn(when);

        return event;
    }

    // --------------------------------------------------
    // onCoursePublished — new CourseRef path (not found)
    // --------------------------------------------------

    @Test
    void onCoursePublished_shouldCreateNewCourseRefWhenNotFound() {
        when(courseRefRepository.findById(courseId)).thenReturn(Optional.empty());
        CoursePublishedEvent event = publishedEvent(occurredAt);

        listener.onCoursePublished(event);

        ArgumentCaptor<CourseRef> captor = ArgumentCaptor.forClass(CourseRef.class);
        verify(courseRefRepository).save(captor.capture());

        CourseRef saved = captor.getValue();
        assertEquals(CourseRefStatus.PUBLISHED, saved.getStatus());
        assertEquals(occurredAt, saved.getSyncedAt());
        assertEquals(trainerId.toString(), saved.getCreatedBy());
    }

    // --------------------------------------------------
    // onCoursePublished — existing CourseRef path (found)
    // --------------------------------------------------

    @Test
    void onCoursePublished_shouldUpdateExistingCourseRef() {
        CourseRef existing = new CourseRef(
                courseId, CourseRefStatus.ARCHIVED, Instant.now().minusSeconds(100), "old-creator");
        when(courseRefRepository.findById(courseId)).thenReturn(Optional.of(existing));

        CoursePublishedEvent event = publishedEvent(occurredAt);

        listener.onCoursePublished(event);

        ArgumentCaptor<CourseRef> captor = ArgumentCaptor.forClass(CourseRef.class);
        verify(courseRefRepository).save(captor.capture());

        CourseRef saved = captor.getValue();
        assertSame(existing, saved);
        assertEquals(CourseRefStatus.PUBLISHED, saved.getStatus());
        assertEquals(occurredAt, saved.getSyncedAt());
        // createdBy was non-null, so it must be preserved
        assertEquals("old-creator", saved.getCreatedBy());
    }

    @Test
    void onCoursePublished_shouldSetCreatedByWhenExistingCourseRefHasNullCreatedBy() {
        CourseRef existing = new CourseRef(
                courseId, CourseRefStatus.ARCHIVED, Instant.now().minusSeconds(100), null);
        when(courseRefRepository.findById(courseId)).thenReturn(Optional.of(existing));

        CoursePublishedEvent event = publishedEvent(occurredAt);

        listener.onCoursePublished(event);

        ArgumentCaptor<CourseRef> captor = ArgumentCaptor.forClass(CourseRef.class);
        verify(courseRefRepository).save(captor.capture());

        assertEquals(trainerId.toString(), captor.getValue().getCreatedBy());
    }

    // --------------------------------------------------
    // onCoursePublished — null occurredAt path
    // --------------------------------------------------

    @Test
    void onCoursePublished_shouldUseNowWhenOccurredAtIsNull() {
        when(courseRefRepository.findById(courseId)).thenReturn(Optional.empty());
        CoursePublishedEvent event = publishedEvent(null);

        Instant before = Instant.now();
        listener.onCoursePublished(event);
        Instant after = Instant.now();

        ArgumentCaptor<CourseRef> captor = ArgumentCaptor.forClass(CourseRef.class);
        verify(courseRefRepository).save(captor.capture());

        Instant syncedAt = captor.getValue().getSyncedAt();
        assertNotNull(syncedAt);
        assertFalse(syncedAt.isBefore(before), "syncedAt should be >= before");
        assertFalse(syncedAt.isAfter(after), "syncedAt should be <= after");
    }

    // --------------------------------------------------
    // onCourseArchived — new CourseRef path
    // --------------------------------------------------

    @Test
    void onCourseArchived_shouldCreateNewCourseRefWhenNotFound() {
        when(courseRefRepository.findById(courseId)).thenReturn(Optional.empty());
        CourseArchivedEvent event = archivedEvent(occurredAt);

        listener.onCourseArchived(event);

        ArgumentCaptor<CourseRef> captor = ArgumentCaptor.forClass(CourseRef.class);
        verify(courseRefRepository).save(captor.capture());

        CourseRef saved = captor.getValue();
        assertEquals(CourseRefStatus.ARCHIVED, saved.getStatus());
        assertEquals(occurredAt, saved.getSyncedAt());
        assertEquals(trainerId.toString(), saved.getCreatedBy());
    }

    // --------------------------------------------------
    // onCourseArchived — existing CourseRef path
    // --------------------------------------------------

    @Test
    void onCourseArchived_shouldUpdateExistingCourseRef() {
        CourseRef existing = new CourseRef(
                courseId, CourseRefStatus.PUBLISHED, Instant.now().minusSeconds(100), "old-creator");
        when(courseRefRepository.findById(courseId)).thenReturn(Optional.of(existing));

        CourseArchivedEvent event = archivedEvent(occurredAt);

        listener.onCourseArchived(event);

        ArgumentCaptor<CourseRef> captor = ArgumentCaptor.forClass(CourseRef.class);
        verify(courseRefRepository).save(captor.capture());

        CourseRef saved = captor.getValue();
        assertSame(existing, saved);
        assertEquals(CourseRefStatus.ARCHIVED, saved.getStatus());
        assertEquals(occurredAt, saved.getSyncedAt());
        assertEquals("old-creator", saved.getCreatedBy());
    }

    @Test
    void onCourseArchived_shouldSetCreatedByWhenExistingCourseRefHasNullCreatedBy() {
        CourseRef existing = new CourseRef(
                courseId, CourseRefStatus.PUBLISHED, Instant.now().minusSeconds(100), null);
        when(courseRefRepository.findById(courseId)).thenReturn(Optional.of(existing));

        CourseArchivedEvent event = archivedEvent(occurredAt);

        listener.onCourseArchived(event);

        ArgumentCaptor<CourseRef> captor = ArgumentCaptor.forClass(CourseRef.class);
        verify(courseRefRepository).save(captor.capture());

        assertEquals(trainerId.toString(), captor.getValue().getCreatedBy());
    }

    // --------------------------------------------------
    // onCourseArchived — null occurredAt path
    // --------------------------------------------------

    @Test
    void onCourseArchived_shouldUseNowWhenOccurredAtIsNull() {
        when(courseRefRepository.findById(courseId)).thenReturn(Optional.empty());
        CourseArchivedEvent event = archivedEvent(null);

        Instant before = Instant.now();
        listener.onCourseArchived(event);
        Instant after = Instant.now();

        ArgumentCaptor<CourseRef> captor = ArgumentCaptor.forClass(CourseRef.class);
        verify(courseRefRepository).save(captor.capture());

        Instant syncedAt = captor.getValue().getSyncedAt();
        assertNotNull(syncedAt);
        assertFalse(syncedAt.isBefore(before));
        assertFalse(syncedAt.isAfter(after));
    }

    // --------------------------------------------------
    // timestampOrNow — direct branch coverage via both paths
    // (already covered above, but explicit for clarity)
    // --------------------------------------------------

    @Test
    void timestampOrNow_shouldReturnOccurredAtWhenNonNull() {
        when(courseRefRepository.findById(courseId)).thenReturn(Optional.empty());
        CoursePublishedEvent event = publishedEvent(occurredAt);

        listener.onCoursePublished(event);

        ArgumentCaptor<CourseRef> captor = ArgumentCaptor.forClass(CourseRef.class);
        verify(courseRefRepository).save(captor.capture());
        assertEquals(occurredAt, captor.getValue().getSyncedAt());
    }

    @Test
    void timestampOrNow_shouldReturnNowWhenNull() {
        when(courseRefRepository.findById(courseId)).thenReturn(Optional.empty());
        CoursePublishedEvent event = publishedEvent(null);

        listener.onCoursePublished(event);

        ArgumentCaptor<CourseRef> captor = ArgumentCaptor.forClass(CourseRef.class);
        verify(courseRefRepository).save(captor.capture());
        assertNotNull(captor.getValue().getSyncedAt());
    }
}