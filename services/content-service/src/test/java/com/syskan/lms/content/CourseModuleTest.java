package com.syskan.lms.content;

import org.junit.jupiter.api.Test;

import com.syskan.lms.content.domain.CourseModule;
import com.syskan.lms.content.domain.Lesson;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CourseModuleTest {

    // --------------------------------------------------
    // 1. Public constructor
    // --------------------------------------------------

    @Test
    void publicConstructor_shouldSetFieldsAndDefaults() {
        UUID courseId = UUID.randomUUID();
        UUID createdBy = UUID.randomUUID();

        CourseModule module = new CourseModule(courseId, "Module Title", "Module Desc", 2, createdBy);

        assertEquals(courseId, module.getCourseId());
        assertEquals("Module Title", module.getTitle());
        assertEquals("Module Desc", module.getDescription());
        assertEquals(2, module.getPosition());
        assertEquals(createdBy, module.getCreatedBy());

        // Field initializer
        assertNotNull(module.getLessons());
        assertTrue(module.getLessons().isEmpty());

        // Not yet persisted
        assertNull(module.getId());
        assertNull(module.getVersion());
        assertNull(module.getCreatedAt());
        assertNull(module.getUpdatedAt());
    }

    // --------------------------------------------------
    // 2. Protected no-arg constructor
    // --------------------------------------------------

    @Test
    void protectedNoArgConstructor_shouldCreateEmptyInstanceWithDefaults() {
        CourseModule module = new CourseModule();

        assertNull(module.getId());
        assertNull(module.getCourseId());
        assertNull(module.getTitle());
        assertNull(module.getDescription());
        assertNull(module.getPosition());
        assertNull(module.getVersion());
        assertNull(module.getCreatedBy());
        assertNull(module.getCreatedAt());
        assertNull(module.getUpdatedAt());

        // Field initializer still applies
        assertNotNull(module.getLessons());
        assertTrue(module.getLessons().isEmpty());
    }

    // --------------------------------------------------
    // 3. @PrePersist onCreate: id is null -> generates UUID
    // --------------------------------------------------

    @Test
    void onCreate_shouldGenerateIdWhenNull() {
        CourseModule module = new CourseModule(
                UUID.randomUUID(), "T", "D", 1, UUID.randomUUID());

        assertNull(module.getId());

        module.onCreate();

        assertNotNull(module.getId());
    }

    // --------------------------------------------------
    // 4. @PrePersist onCreate: id already set -> keeps it
    // --------------------------------------------------

    @Test
    void onCreate_shouldPreserveExistingId() {
        CourseModule module = new CourseModule(
                UUID.randomUUID(), "T", "D", 1, UUID.randomUUID());
        UUID presetId = UUID.randomUUID();
        setPrivateField(module, "id", presetId);

        module.onCreate();

        assertEquals(presetId, module.getId());
    }

    // --------------------------------------------------
    // 5. @PrePersist onCreate: timestamps set
    // --------------------------------------------------

    @Test
    void onCreate_shouldSetCreatedAtAndUpdatedAt() {
        CourseModule module = new CourseModule(
                UUID.randomUUID(), "T", "D", 1, UUID.randomUUID());

        assertNull(module.getCreatedAt());
        assertNull(module.getUpdatedAt());

        module.onCreate();

        assertNotNull(module.getCreatedAt());
        assertNotNull(module.getUpdatedAt());
        assertEquals(module.getCreatedAt(), module.getUpdatedAt());
    }

    // --------------------------------------------------
    // 6. @PreUpdate onUpdate: updates updatedAt only
    // --------------------------------------------------

    @Test
    void onUpdate_shouldUpdateUpdatedAtAndPreserveCreatedAt() throws InterruptedException {
        CourseModule module = new CourseModule(
                UUID.randomUUID(), "T", "D", 1, UUID.randomUUID());
        module.onCreate();

        Instant originalCreatedAt = module.getCreatedAt();
        Instant originalUpdatedAt = module.getUpdatedAt();

        Thread.sleep(5);

        module.onUpdate();

        assertEquals(originalCreatedAt, module.getCreatedAt());
        assertNotNull(module.getUpdatedAt());
        assertTrue(module.getUpdatedAt().isAfter(originalUpdatedAt));
    }

    // --------------------------------------------------
    // 7. Setters and getters round-trip
    // --------------------------------------------------

    @Test
    void settersAndGetters_shouldRoundTrip() {
        CourseModule module = new CourseModule();

        UUID courseId = UUID.randomUUID();
        module.setCourseId(courseId);
        module.setTitle("New Title");
        module.setDescription("New Desc");
        module.setPosition(5);

        assertEquals(courseId, module.getCourseId());
        assertEquals("New Title", module.getTitle());
        assertEquals("New Desc", module.getDescription());
        assertEquals(5, module.getPosition());
    }

    // --------------------------------------------------
    // 8. getLessons returns mutable list, initially empty
    // --------------------------------------------------

    @Test
    void getLessons_shouldReturnMutableList() {
        CourseModule module = new CourseModule();

        List<Lesson> lessons = module.getLessons();
        assertNotNull(lessons);
        assertTrue(lessons.isEmpty());

        // Verify it's the same instance on repeated calls
        assertSame(lessons, module.getLessons());

        // Verify list can be modified (entity has no setter for lessons)
        Lesson lesson = new Lesson(module, "L", "D", 1, true, UUID.randomUUID());
        lessons.add(lesson);

        assertEquals(1, module.getLessons().size());
        assertSame(lesson, module.getLessons().get(0));
    }

    // --------------------------------------------------
    // 9. Getter-only fields via reflection
    // --------------------------------------------------

    @Test
    void getterOnlyFields_shouldReturnSetValues() {
        CourseModule module = new CourseModule();

        UUID id = UUID.randomUUID();
        UUID createdBy = UUID.randomUUID();
        Instant createdAt = Instant.now();
        Instant updatedAt = Instant.now();
        Long version = 4L;

        setPrivateField(module, "id", id);
        setPrivateField(module, "createdBy", createdBy);
        setPrivateField(module, "createdAt", createdAt);
        setPrivateField(module, "updatedAt", updatedAt);
        setPrivateField(module, "version", version);

        assertEquals(id, module.getId());
        assertEquals(createdBy, module.getCreatedBy());
        assertEquals(createdAt, module.getCreatedAt());
        assertEquals(updatedAt, module.getUpdatedAt());
        assertEquals(version, module.getVersion());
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