package com.syskan.lms.content.infrastructure;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.syskan.lms.content.domain.CourseRef;
import com.syskan.lms.content.domain.CourseRefStatus;
import com.syskan.lms.content.domain.event.CourseEventEnvelope;
import com.syskan.lms.content.domain.event.CourseEventPayload;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CourseLifecycleListenerTest {

    @Mock
    private CourseRefRepository courseRefRepository;

    @Mock
    private ObjectMapper objectMapper;

    private CourseLifecycleListener listener;

    private UUID courseId;
    private UUID trainerId;

    @BeforeEach
    void setUp() {
        listener = new CourseLifecycleListener(courseRefRepository, objectMapper);
        courseId = UUID.randomUUID();
        trainerId = UUID.randomUUID();
    }

    // --------------------------------------------------
    // Helpers
    // --------------------------------------------------

    private CourseEventEnvelope envelope(String eventType, UUID cId, UUID tId) {
        CourseEventPayload payload = mock(CourseEventPayload.class);
        lenient().when(payload.getCourseId()).thenReturn(cId);
        lenient().when(payload.getTrainerId()).thenReturn(tId);

        CourseEventEnvelope env = mock(CourseEventEnvelope.class);
        lenient().when(env.getEventType()).thenReturn(eventType);
        lenient().when(env.getPayload()).thenReturn(payload);

        return env;
    }

    private void stubParse(CourseEventEnvelope env) throws IOException {
        when(objectMapper.readValue(any(String.class), eq(CourseEventEnvelope.class)))
                .thenReturn(env);
    }

    // --------------------------------------------------
    // onCourseEvent — parse failure
    // --------------------------------------------------

    // --------------------------------------------------
    // onCourseEvent — null envelope / null payload
    // --------------------------------------------------

    @Test
    void onCourseEvent_shouldIgnoreWhenEnvelopeIsNull() throws IOException {
        when(objectMapper.readValue(any(String.class), eq(CourseEventEnvelope.class)))
                .thenReturn(null);

        assertDoesNotThrow(() -> listener.onCourseEvent("{}"));

        verifyNoInteractions(courseRefRepository);
    }

    @Test
    void onCourseEvent_shouldIgnoreWhenPayloadIsNull() throws IOException {
        CourseEventEnvelope env = mock(CourseEventEnvelope.class);
        when(env.getPayload()).thenReturn(null);

        when(objectMapper.readValue(any(String.class), eq(CourseEventEnvelope.class)))
                .thenReturn(env);

        assertDoesNotThrow(() -> listener.onCourseEvent("{}"));

        verifyNoInteractions(courseRefRepository);
    }

    // --------------------------------------------------
    // onCourseEvent — missing identifiers
    // --------------------------------------------------

    @Test
    void onCourseEvent_shouldIgnoreWhenCourseIdMissing() throws IOException {
        CourseEventEnvelope env = envelope("CoursePublished", null, trainerId);
        stubParse(env);

        assertDoesNotThrow(() -> listener.onCourseEvent("{}"));

        verifyNoInteractions(courseRefRepository);
    }

    @Test
    void onCourseEvent_shouldIgnoreWhenTrainerIdMissing() throws IOException {
        CourseEventEnvelope env = envelope("CoursePublished", courseId, null);
        stubParse(env);

        assertDoesNotThrow(() -> listener.onCourseEvent("{}"));

        verifyNoInteractions(courseRefRepository);
    }

    // --------------------------------------------------
    // onCourseEvent — CoursePublished dispatch
    // --------------------------------------------------

    @Test
    void onCourseEvent_shouldUpsertPublishedWhenCoursePublished() throws IOException {
        CourseEventEnvelope env = envelope("CoursePublished", courseId, trainerId);
        stubParse(env);
        when(courseRefRepository.findById(courseId)).thenReturn(Optional.empty());

        listener.onCourseEvent("{}");

        ArgumentCaptor<CourseRef> captor = ArgumentCaptor.forClass(CourseRef.class);
        verify(courseRefRepository).save(captor.capture());

        CourseRef saved = captor.getValue();
        assertEquals(CourseRefStatus.PUBLISHED, saved.getStatus());
        assertEquals(trainerId.toString(), saved.getCreatedBy());
        assertNotNull(saved.getSyncedAt());
    }

    // --------------------------------------------------
    // onCourseEvent — CourseArchived dispatch
    // --------------------------------------------------

    @Test
    void onCourseEvent_shouldUpsertArchivedWhenCourseArchived() throws IOException {
        CourseEventEnvelope env = envelope("CourseArchived", courseId, trainerId);
        stubParse(env);
        when(courseRefRepository.findById(courseId)).thenReturn(Optional.empty());

        listener.onCourseEvent("{}");

        ArgumentCaptor<CourseRef> captor = ArgumentCaptor.forClass(CourseRef.class);
        verify(courseRefRepository).save(captor.capture());

        CourseRef saved = captor.getValue();
        assertEquals(CourseRefStatus.ARCHIVED, saved.getStatus());
        assertEquals(trainerId.toString(), saved.getCreatedBy());
        assertNotNull(saved.getSyncedAt());
    }

    // --------------------------------------------------
    // onCourseEvent — unknown event type
    // --------------------------------------------------

    @Test
    void onCourseEvent_shouldIgnoreUnsupportedEventType() throws IOException {
        CourseEventEnvelope env = envelope("SomethingElse", courseId, trainerId);
        stubParse(env);

        assertDoesNotThrow(() -> listener.onCourseEvent("{}"));

        verifyNoInteractions(courseRefRepository);
    }

    // --------------------------------------------------
    // upsertCourseRef — existing CourseRef path
    // --------------------------------------------------

    @Test
    void onCourseEvent_shouldUpdateExistingCourseRef() throws IOException {
        CourseEventEnvelope env = envelope("CoursePublished", courseId, trainerId);
        stubParse(env);

        CourseRef existing = new CourseRef(
                courseId, CourseRefStatus.ARCHIVED, Instant.now().minusSeconds(100), "old-creator");
        when(courseRefRepository.findById(courseId)).thenReturn(Optional.of(existing));

        listener.onCourseEvent("{}");

        ArgumentCaptor<CourseRef> captor = ArgumentCaptor.forClass(CourseRef.class);
        verify(courseRefRepository).save(captor.capture());

        CourseRef saved = captor.getValue();
        assertSame(existing, saved);
        assertEquals(CourseRefStatus.PUBLISHED, saved.getStatus());
        assertEquals("old-creator", saved.getCreatedBy());
    }

    @Test
    void onCourseEvent_shouldSetCreatedByWhenExistingCourseRefHasNullCreatedBy() throws IOException {
        CourseEventEnvelope env = envelope("CourseArchived", courseId, trainerId);
        stubParse(env);

        CourseRef existing = new CourseRef(
                courseId, CourseRefStatus.PUBLISHED, Instant.now().minusSeconds(100), null);
        when(courseRefRepository.findById(courseId)).thenReturn(Optional.of(existing));

        listener.onCourseEvent("{}");

        ArgumentCaptor<CourseRef> captor = ArgumentCaptor.forClass(CourseRef.class);
        verify(courseRefRepository).save(captor.capture());

        assertEquals(trainerId.toString(), captor.getValue().getCreatedBy());
    }

    // --------------------------------------------------
    // upsertCourseRef — syncedAt is "now"-ish
    // --------------------------------------------------

    @Test
    void onCourseEvent_shouldSetSyncedAtToNow() throws IOException {
        CourseEventEnvelope env = envelope("CoursePublished", courseId, trainerId);
        stubParse(env);
        when(courseRefRepository.findById(courseId)).thenReturn(Optional.empty());

        Instant before = Instant.now();
        listener.onCourseEvent("{}");
        Instant after = Instant.now();

        ArgumentCaptor<CourseRef> captor = ArgumentCaptor.forClass(CourseRef.class);
        verify(courseRefRepository).save(captor.capture());

        Instant syncedAt = captor.getValue().getSyncedAt();
        assertNotNull(syncedAt);
        assertFalse(syncedAt.isBefore(before));
        assertFalse(syncedAt.isAfter(after));
    }
}