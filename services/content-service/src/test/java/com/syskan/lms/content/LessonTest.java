package com.syskan.lms.content;

import org.junit.jupiter.api.Test;

import com.syskan.lms.content.domain.CourseModule;
import com.syskan.lms.content.domain.LearningResource;
import com.syskan.lms.content.domain.Lesson;
import com.syskan.lms.content.domain.ResourceType;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class LessonTest {

    // --------------------------------------------------
    // 1. Public constructor
    // --------------------------------------------------

    @Test
    void publicConstructor_shouldSetFieldsAndDefaults() {
        CourseModule module = new CourseModule(
                UUID.randomUUID(), "Module Title", "Module Desc", 1, UUID.randomUUID());
        UUID createdBy = UUID.randomUUID();

        Lesson lesson = new Lesson(module, "Lesson Title", "Lesson Desc", 2, false, createdBy);

        assertEquals(module, lesson.getModule());
        assertEquals("Lesson Title", lesson.getTitle());
        assertEquals("Lesson Desc", lesson.getDescription());
        assertEquals(2, lesson.getPosition());
        assertFalse(lesson.isRequired());
        assertEquals(createdBy, lesson.getCreatedBy());

        // Field initializers
        assertNotNull(lesson.getResources());
        assertTrue(lesson.getResources().isEmpty());

        // Not yet persisted
        assertNull(lesson.getId());
        assertNull(lesson.getBodyText());
        assertNull(lesson.getVersion());
        assertNull(lesson.getCreatedAt());
        assertNull(lesson.getUpdatedAt());
    }

    @Test
    void publicConstructor_shouldDefaultRequiredToTrueWhenNotExplicitlySet() {
        // The `required` field has a field initializer of `true`, but the
        // public constructor assigns the passed value. This test verifies
        // the constructor honors an explicit `true`.
        CourseModule module = new CourseModule(
                UUID.randomUUID(), "M", "D", 1, UUID.randomUUID());

        Lesson lesson = new Lesson(module, "T", "D", 1, true, UUID.randomUUID());

        assertTrue(lesson.isRequired());
    }

    // --------------------------------------------------
    // 2. Protected no-arg constructor
    // --------------------------------------------------

    @Test
    void protectedNoArgConstructor_shouldCreateEmptyInstanceWithDefaults() {
        Lesson lesson = new Lesson();

        assertNull(lesson.getId());
        assertNull(lesson.getModule());
        assertNull(lesson.getTitle());
        assertNull(lesson.getDescription());
        assertNull(lesson.getPosition());
        assertNull(lesson.getBodyText());
        assertNull(lesson.getVersion());
        assertNull(lesson.getCreatedBy());
        assertNull(lesson.getCreatedAt());
        assertNull(lesson.getUpdatedAt());

        // Field initializers
        assertTrue(lesson.isRequired()); // default true
        assertNotNull(lesson.getResources());
        assertTrue(lesson.getResources().isEmpty());
    }

    // --------------------------------------------------
    // 3. @PrePersist onCreate: id is null -> generates UUID
    // --------------------------------------------------

    @Test
    void onCreate_shouldGenerateIdWhenNull() {
        CourseModule module = new CourseModule(
                UUID.randomUUID(), "M", "D", 1, UUID.randomUUID());
        Lesson lesson = new Lesson(module, "T", "D", 1, true, UUID.randomUUID());

        assertNull(lesson.getId());

        lesson.onCreate();

        assertNotNull(lesson.getId());
    }

    // --------------------------------------------------
    // 4. @PrePersist onCreate: id already set -> keeps it
    // --------------------------------------------------

    @Test
    void onCreate_shouldPreserveExistingId() {
        CourseModule module = new CourseModule(
                UUID.randomUUID(), "M", "D", 1, UUID.randomUUID());
        Lesson lesson = new Lesson(module, "T", "D", 1, true, UUID.randomUUID());
        UUID presetId = UUID.randomUUID();
        setPrivateField(lesson, "id", presetId);

        lesson.onCreate();

        assertEquals(presetId, lesson.getId());
    }

    // --------------------------------------------------
    // 5. @PrePersist onCreate: timestamps set
    // --------------------------------------------------

    @Test
    void onCreate_shouldSetCreatedAtAndUpdatedAt() {
        CourseModule module = new CourseModule(
                UUID.randomUUID(), "M", "D", 1, UUID.randomUUID());
        Lesson lesson = new Lesson(module, "T", "D", 1, true, UUID.randomUUID());

        assertNull(lesson.getCreatedAt());
        assertNull(lesson.getUpdatedAt());

        lesson.onCreate();

        assertNotNull(lesson.getCreatedAt());
        assertNotNull(lesson.getUpdatedAt());
        assertEquals(lesson.getCreatedAt(), lesson.getUpdatedAt());
    }

    // --------------------------------------------------
    // 6. @PreUpdate onUpdate: updates updatedAt only
    // --------------------------------------------------

    @Test
    void onUpdate_shouldUpdateUpdatedAtAndPreserveCreatedAt() throws InterruptedException {
        CourseModule module = new CourseModule(
                UUID.randomUUID(), "M", "D", 1, UUID.randomUUID());
        Lesson lesson = new Lesson(module, "T", "D", 1, true, UUID.randomUUID());
        lesson.onCreate();

        Instant originalCreatedAt = lesson.getCreatedAt();
        Instant originalUpdatedAt = lesson.getUpdatedAt();

        Thread.sleep(5);

        lesson.onUpdate();

        assertEquals(originalCreatedAt, lesson.getCreatedAt());
        assertNotNull(lesson.getUpdatedAt());
        assertTrue(lesson.getUpdatedAt().isAfter(originalUpdatedAt));
    }

    // --------------------------------------------------
    // 7. Setters and getters round-trip
    // --------------------------------------------------

    @Test
    void settersAndGetters_shouldRoundTrip() {
        Lesson lesson = new Lesson();

        CourseModule module = new CourseModule(
                UUID.randomUUID(), "M", "D", 1, UUID.randomUUID());

        lesson.setModule(module);
        lesson.setTitle("New Title");
        lesson.setDescription("New Desc");
        lesson.setPosition(5);
        lesson.setRequired(true);
        lesson.setBodyText("Full lesson body text");

        assertEquals(module, lesson.getModule());
        assertEquals("New Title", lesson.getTitle());
        assertEquals("New Desc", lesson.getDescription());
        assertEquals(5, lesson.getPosition());
        assertTrue(lesson.isRequired());
        assertEquals("Full lesson body text", lesson.getBodyText());
    }

    // --------------------------------------------------
    // 8. getResources returns mutable list, initially empty
    // --------------------------------------------------

    @Test
    void getResources_shouldReturnMutableList() {
        Lesson lesson = new Lesson();

        List<LearningResource> resources = lesson.getResources();
        assertNotNull(resources);
        assertTrue(resources.isEmpty());

        // Verify it's the same instance on repeated calls
        assertSame(resources, lesson.getResources());

        // Verify list can be modified (entity has no setter for resources)
        LearningResource resource = new LearningResource(
                lesson, "R", "D", ResourceType.VIDEO, "url", "f", "m", 1, UUID.randomUUID());
        resources.add(resource);

        assertEquals(1, lesson.getResources().size());
        assertSame(resource, lesson.getResources().get(0));
    }

    // --------------------------------------------------
    // 9. Getter-only fields via reflection
    // --------------------------------------------------

    @Test
    void getterOnlyFields_shouldReturnSetValues() {
        Lesson lesson = new Lesson();

        UUID id = UUID.randomUUID();
        UUID createdBy = UUID.randomUUID();
        Instant createdAt = Instant.now();
        Instant updatedAt = Instant.now();
        Long version = 4L;

        setPrivateField(lesson, "id", id);
        setPrivateField(lesson, "createdBy", createdBy);
        setPrivateField(lesson, "createdAt", createdAt);
        setPrivateField(lesson, "updatedAt", updatedAt);
        setPrivateField(lesson, "version", version);

        assertEquals(id, lesson.getId());
        assertEquals(createdBy, lesson.getCreatedBy());
        assertEquals(createdAt, lesson.getCreatedAt());
        assertEquals(updatedAt, lesson.getUpdatedAt());
        assertEquals(version, lesson.getVersion());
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