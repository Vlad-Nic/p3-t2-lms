package com.syskan.lms.content;

import org.junit.jupiter.api.Test;

import com.syskan.lms.content.domain.LearningResource;
import com.syskan.lms.content.domain.Lesson;
import com.syskan.lms.content.domain.ResourceType;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class LearningResourceTest {

    private Lesson lesson;

    private LearningResource buildFullResource() {
        lesson = new Lesson(
                null, // module - not needed for this test
                "Lesson Title",
                "Lesson Desc",
                1,
                true,
                UUID.randomUUID()
        );
        return new LearningResource(
                lesson,
                "Resource Title",
                "Resource Desc",
                ResourceType.VIDEO,
                "https://example.com/video.mp4",
                "video.mp4",
                "video/mp4",
                1,
                UUID.randomUUID()
        );
    }

    // --------------------------------------------------
    // 1. Constructor: full args
    // --------------------------------------------------

    @Test
    void constructor_shouldSetAllFields() {
        UUID createdBy = UUID.randomUUID();
        LearningResource resource = new LearningResource(
                lesson,
                "Title",
                "Description",
                ResourceType.IMAGE,
                "https://example.com/doc.pdf",
                "doc.pdf",
                "application/pdf",
                2,
                createdBy
        );

        assertEquals(lesson, resource.getLesson());
        assertEquals("Title", resource.getTitle());
        assertEquals("Description", resource.getDescription());
        assertEquals(ResourceType.IMAGE, resource.getResourceType());
        assertEquals("https://example.com/doc.pdf", resource.getResourceUrl());
        assertEquals("doc.pdf", resource.getFileName());
        assertEquals("application/pdf", resource.getMimeType());
        assertEquals(2, resource.getDisplayOrder());
        assertEquals(createdBy, resource.getCreatedBy());
    }

    // --------------------------------------------------
    // 2. Protected no-arg constructor
    // --------------------------------------------------

    @Test
    void protectedNoArgConstructor_shouldCreateEmptyInstance() {
        LearningResource resource = new LearningResource();

        assertNull(resource.getId());
        assertNull(resource.getLesson());
        assertNull(resource.getTitle());
        assertNull(resource.getDescription());
        assertNull(resource.getResourceType());
        assertNull(resource.getResourceUrl());
        assertNull(resource.getFileName());
        assertNull(resource.getMimeType());
        assertNull(resource.getDisplayOrder());
        assertNull(resource.getVersion());
        assertNull(resource.getCreatedBy());
        assertNull(resource.getCreatedAt());
        assertNull(resource.getUpdatedAt());
    }

    // --------------------------------------------------
    // 3. @PrePersist onCreate: id is null -> generates UUID
    // --------------------------------------------------

    @Test
    void onCreate_shouldGenerateIdWhenNull() {
        LearningResource resource = buildFullResource();

        assertNull(resource.getId());
        assertNull(resource.getCreatedAt());
        assertNull(resource.getUpdatedAt());

        resource.onCreate();

        assertNotNull(resource.getId());
        assertNotNull(resource.getCreatedAt());
        assertNotNull(resource.getUpdatedAt());
        assertEquals(resource.getCreatedAt(), resource.getUpdatedAt());
    }

    // --------------------------------------------------
    // 4. @PrePersist onCreate: id already set -> keeps it
    // --------------------------------------------------

    @Test
    void onCreate_shouldPreserveExistingId() {
        LearningResource resource = buildFullResource();
        UUID presetId = UUID.randomUUID();

        // Reflectively set the private id field
        setPrivateField(resource, "id", presetId);

        resource.onCreate();

        assertEquals(presetId, resource.getId());
        assertNotNull(resource.getCreatedAt());
        assertNotNull(resource.getUpdatedAt());
    }

    // --------------------------------------------------
    // 5. @PreUpdate onUpdate: updates updatedAt
    // --------------------------------------------------

    @Test
    void onUpdate_shouldSetUpdatedAt() throws InterruptedException {
        LearningResource resource = buildFullResource();
        resource.onCreate();

        Instant originalUpdatedAt = resource.getUpdatedAt();

        // Ensure a measurable time gap
        Thread.sleep(5);

        resource.onUpdate();

        assertNotNull(resource.getUpdatedAt());
        assertTrue(resource.getUpdatedAt().isAfter(originalUpdatedAt));
        // createdAt must not change
        assertEquals(resource.getCreatedAt(), resource.getCreatedAt());
    }

    // --------------------------------------------------
    // 6. All getters and setters
    // --------------------------------------------------

    @Test
    void settersAndGetters_shouldRoundTrip() {
        LearningResource resource = new LearningResource();

        Lesson newLesson = new Lesson(null, "L", "D", 1, true, UUID.randomUUID());
        resource.setLesson(newLesson);
        resource.setTitle("New Title");
        resource.setDescription("New Desc");
        resource.setResourceType(ResourceType.LINK);
        resource.setResourceUrl("https://example.com/link");
        resource.setFileName("link.txt");
        resource.setMimeType("text/plain");
        resource.setDisplayOrder(5);

        assertEquals(newLesson, resource.getLesson());
        assertEquals("New Title", resource.getTitle());
        assertEquals("New Desc", resource.getDescription());
        assertEquals(ResourceType.LINK, resource.getResourceType());
        assertEquals("https://example.com/link", resource.getResourceUrl());
        assertEquals("link.txt", resource.getFileName());
        assertEquals("text/plain", resource.getMimeType());
        assertEquals(5, resource.getDisplayOrder());
    }

    // --------------------------------------------------
    // 7. Getter-only fields (id, version, createdBy, timestamps)
    // --------------------------------------------------

    @Test
    void getterOnlyFields_shouldReturnSetValues() {
        LearningResource resource = new LearningResource();

        UUID id = UUID.randomUUID();
        UUID createdBy = UUID.randomUUID();
        Instant createdAt = Instant.now();
        Instant updatedAt = Instant.now();
        Long version = 3L;

        setPrivateField(resource, "id", id);
        setPrivateField(resource, "createdBy", createdBy);
        setPrivateField(resource, "createdAt", createdAt);
        setPrivateField(resource, "updatedAt", updatedAt);
        setPrivateField(resource, "version", version);

        assertEquals(id, resource.getId());
        assertEquals(createdBy, resource.getCreatedBy());
        assertEquals(createdAt, resource.getCreatedAt());
        assertEquals(updatedAt, resource.getUpdatedAt());
        assertEquals(version, resource.getVersion());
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