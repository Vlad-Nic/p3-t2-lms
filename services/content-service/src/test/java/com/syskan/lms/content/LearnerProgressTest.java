package com.syskan.lms.content;

import org.junit.jupiter.api.Test;

import com.syskan.lms.content.domain.LearnerProgress;
import com.syskan.lms.content.domain.Lesson;
import com.syskan.lms.content.domain.ProgressStatus;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class LearnerProgressTest {

    private Lesson buildLesson() {
        return new Lesson(
                null,
                "Lesson Title",
                "Lesson Desc",
                1,
                true,
                UUID.randomUUID()
        );
    }

    // --------------------------------------------------
    // 1. Public constructor
    // --------------------------------------------------

    @Test
    void publicConstructor_shouldSetFieldsAndDefaults() {
        UUID learnerId = UUID.randomUUID();
        Lesson lesson = buildLesson();
        String createdBy = "actor-1";

        LearnerProgress progress = new LearnerProgress(learnerId, lesson, createdBy);

        assertEquals(learnerId, progress.getLearnerId());
        assertEquals(lesson, progress.getLesson());
        assertEquals(createdBy, progress.getCreatedBy());

        // Field initializers
        assertEquals(ProgressStatus.NOT_STARTED, progress.getStatus());
        assertEquals(0, progress.getProgressPercent());

        // Not yet persisted
        assertNull(progress.getId());
        assertNull(progress.getStartedAt());
        assertNull(progress.getCompletedAt());
        assertNull(progress.getVersion());
        assertNull(progress.getCreatedAt());
        assertNull(progress.getUpdatedAt());
    }

    // --------------------------------------------------
    // 2. Protected no-arg constructor
    // --------------------------------------------------

    @Test
    void protectedNoArgConstructor_shouldCreateEmptyInstanceWithDefaults() {
        LearnerProgress progress = new LearnerProgress();

        assertNull(progress.getId());
        assertNull(progress.getLearnerId());
        assertNull(progress.getLesson());
        assertNull(progress.getCreatedBy());
        assertNull(progress.getStartedAt());
        assertNull(progress.getCompletedAt());
        assertNull(progress.getVersion());
        assertNull(progress.getCreatedAt());
        assertNull(progress.getUpdatedAt());

        // Field initializers still apply
        assertEquals(ProgressStatus.NOT_STARTED, progress.getStatus());
        assertEquals(0, progress.getProgressPercent());
    }

    // --------------------------------------------------
    // 3. @PrePersist onCreate: id is null -> generates UUID
    // --------------------------------------------------

    @Test
    void onCreate_shouldGenerateIdWhenNull() {
        LearnerProgress progress = new LearnerProgress(UUID.randomUUID(), buildLesson(), "actor");

        assertNull(progress.getId());

        progress.onCreate();

        assertNotNull(progress.getId());
    }

    // --------------------------------------------------
    // 4. @PrePersist onCreate: id already set -> keeps it
    // --------------------------------------------------

    @Test
    void onCreate_shouldPreserveExistingId() {
        LearnerProgress progress = new LearnerProgress(UUID.randomUUID(), buildLesson(), "actor");
        UUID presetId = UUID.randomUUID();
        setPrivateField(progress, "id", presetId);

        progress.onCreate();

        assertEquals(presetId, progress.getId());
    }

    // --------------------------------------------------
    // 5. @PrePersist onCreate: createdBy null -> "system"
    // --------------------------------------------------

    @Test
    void onCreate_shouldDefaultCreatedByToSystemWhenNull() {
        LearnerProgress progress = new LearnerProgress(UUID.randomUUID(), buildLesson(), null);

        progress.onCreate();

        assertEquals("system", progress.getCreatedBy());
    }

    // --------------------------------------------------
    // 6. @PrePersist onCreate: createdBy blank -> "system"
    // --------------------------------------------------

    @Test
    void onCreate_shouldDefaultCreatedByToSystemWhenBlank() {
        LearnerProgress progress = new LearnerProgress(UUID.randomUUID(), buildLesson(), "   ");

        progress.onCreate();

        assertEquals("system", progress.getCreatedBy());
    }

    // --------------------------------------------------
    // 7. @PrePersist onCreate: createdBy present -> preserved
    // --------------------------------------------------

    @Test
    void onCreate_shouldPreserveCreatedByWhenPresent() {
        LearnerProgress progress = new LearnerProgress(UUID.randomUUID(), buildLesson(), "actor");

        progress.onCreate();

        assertEquals("actor", progress.getCreatedBy());
    }

    // --------------------------------------------------
    // 8. @PrePersist onCreate: timestamps set
    // --------------------------------------------------

    @Test
    void onCreate_shouldSetCreatedAtAndUpdatedAt() {
        LearnerProgress progress = new LearnerProgress(UUID.randomUUID(), buildLesson(), "actor");

        assertNull(progress.getCreatedAt());
        assertNull(progress.getUpdatedAt());

        progress.onCreate();

        assertNotNull(progress.getCreatedAt());
        assertNotNull(progress.getUpdatedAt());
        assertEquals(progress.getCreatedAt(), progress.getUpdatedAt());
    }

    // --------------------------------------------------
    // 9. @PreUpdate onUpdate: updates updatedAt only
    // --------------------------------------------------

    @Test
    void onUpdate_shouldUpdateUpdatedAtAndPreserveCreatedAt() throws InterruptedException {
        LearnerProgress progress = new LearnerProgress(UUID.randomUUID(), buildLesson(), "actor");
        progress.onCreate();

        Instant originalCreatedAt = progress.getCreatedAt();
        Instant originalUpdatedAt = progress.getUpdatedAt();

        Thread.sleep(5);

        progress.onUpdate();

        assertEquals(originalCreatedAt, progress.getCreatedAt());
        assertNotNull(progress.getUpdatedAt());
        assertTrue(progress.getUpdatedAt().isAfter(originalUpdatedAt));
    }

    // --------------------------------------------------
    // 10. Setters and getters round-trip
    // --------------------------------------------------

    @Test
    void settersAndGetters_shouldRoundTrip() {
        LearnerProgress progress = new LearnerProgress();

        UUID learnerId = UUID.randomUUID();
        Lesson lesson = buildLesson();
        Instant startedAt = Instant.now().minusSeconds(60);
        Instant completedAt = Instant.now();

        progress.setLearnerId(learnerId);
        progress.setLesson(lesson);
        progress.setStatus(ProgressStatus.COMPLETED);
        progress.setProgressPercent(100);
        progress.setStartedAt(startedAt);
        progress.setCompletedAt(completedAt);

        assertEquals(learnerId, progress.getLearnerId());
        assertEquals(lesson, progress.getLesson());
        assertEquals(ProgressStatus.COMPLETED, progress.getStatus());
        assertEquals(100, progress.getProgressPercent());
        assertEquals(startedAt, progress.getStartedAt());
        assertEquals(completedAt, progress.getCompletedAt());
    }

    // --------------------------------------------------
    // 11. Getter-only fields via reflection
    // --------------------------------------------------

    @Test
    void getterOnlyFields_shouldReturnSetValues() {
        LearnerProgress progress = new LearnerProgress();

        UUID id = UUID.randomUUID();
        UUID createdBy = UUID.randomUUID();
        Instant createdAt = Instant.now();
        Instant updatedAt = Instant.now();
        Long version = 7L;

        setPrivateField(progress, "id", id);
        setPrivateField(progress, "createdBy", createdBy.toString());
        setPrivateField(progress, "createdAt", createdAt);
        setPrivateField(progress, "updatedAt", updatedAt);
        setPrivateField(progress, "version", version);

        assertEquals(id, progress.getId());
        assertEquals(createdBy.toString(), progress.getCreatedBy());
        assertEquals(createdAt, progress.getCreatedAt());
        assertEquals(updatedAt, progress.getUpdatedAt());
        assertEquals(version, progress.getVersion());
    }

    // --------------------------------------------------
    // Helper: reflection to set private fields
    // --------------------------------------------------

    private static void setPrivateField(Object target, String fieldName, Object value) {
        try {
            var field = target.getClass().getDeclaredField(fieldName);
            field.setAccessible(true);
            field.set(target, value);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}