package com.revature.p2.team.lms.content.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

// Lives in the same package as LearningResource so the protected
// constructor and the @PrePersist / @PreUpdate callbacks are accessible.
class LearningResourceTest {

    private static ResourceType anyType() {
        return ResourceType.values()[0];
    }

    private static ResourceType otherType() {
        ResourceType[] values = ResourceType.values();
        return values[values.length - 1];
    }

    @Test
    void protectedNoArgConstructor_createsEmptyResource() {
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
        assertNull(resource.getCreatedBy());
        assertNull(resource.getCreatedAt());
        assertNull(resource.getUpdatedAt());
    }

    @Test
    void parameterizedConstructor_setsAllFields() {
        Lesson lesson = mock(Lesson.class);

        LearningResource resource = new LearningResource(
                lesson,
                "Slides",
                "Intro deck",
                anyType(),
                "https://example.com/deck.pdf",
                "deck.pdf",
                "application/pdf",
                3,
                7L
        );

        assertNull(resource.getId());
        assertSame(lesson, resource.getLesson());
        assertEquals("Slides", resource.getTitle());
        assertEquals("Intro deck", resource.getDescription());
        assertEquals(anyType(), resource.getResourceType());
        assertEquals("https://example.com/deck.pdf", resource.getResourceUrl());
        assertEquals("deck.pdf", resource.getFileName());
        assertEquals("application/pdf", resource.getMimeType());
        assertEquals(3, (int) resource.getDisplayOrder());
        assertEquals(7L, (long) resource.getCreatedBy());
        // Audit timestamps are only populated by the JPA lifecycle callbacks
        assertNull(resource.getCreatedAt());
        assertNull(resource.getUpdatedAt());
    }

    @Test
    void setters_updateFields() {
        LearningResource resource = new LearningResource();
        Lesson lesson = mock(Lesson.class);

        resource.setLesson(lesson);
        resource.setTitle("New title");
        resource.setDescription("New description");
        resource.setResourceType(otherType());
        resource.setResourceUrl("https://example.com/new");
        resource.setFileName("new.mp4");
        resource.setMimeType("video/mp4");
        resource.setDisplayOrder(9);

        assertSame(lesson, resource.getLesson());
        assertEquals("New title", resource.getTitle());
        assertEquals("New description", resource.getDescription());
        assertEquals(otherType(), resource.getResourceType());
        assertEquals("https://example.com/new", resource.getResourceUrl());
        assertEquals("new.mp4", resource.getFileName());
        assertEquals("video/mp4", resource.getMimeType());
        assertEquals(9, (int) resource.getDisplayOrder());
    }

    @Test
    void onCreate_setsCreatedAtAndUpdatedAtToSameInstant() {
        LearningResource resource = new LearningResource();
        Instant before = Instant.now();

        resource.onCreate();

        Instant after = Instant.now();
        assertNotNull(resource.getCreatedAt());
        assertNotNull(resource.getUpdatedAt());
        assertEquals(resource.getCreatedAt(), resource.getUpdatedAt());
        assertTrue(!resource.getCreatedAt().isBefore(before));
        assertTrue(!resource.getCreatedAt().isAfter(after));
    }

    @Test
    void onUpdate_refreshesUpdatedAtAndLeavesCreatedAtUntouched() throws InterruptedException {
        LearningResource resource = new LearningResource();
        resource.onCreate();
        Instant createdAt = resource.getCreatedAt();
        Instant firstUpdatedAt = resource.getUpdatedAt();

        Thread.sleep(5); // ensure the clock advances
        resource.onUpdate();

        assertEquals(createdAt, resource.getCreatedAt());
        assertNotNull(resource.getUpdatedAt());
        assertTrue(resource.getUpdatedAt().isAfter(firstUpdatedAt));
    }

    @Test
    void onUpdate_withoutPriorCreate_stillSetsUpdatedAt() {
        LearningResource resource = new LearningResource();

        resource.onUpdate();

        assertNotNull(resource.getUpdatedAt());
        assertNull(resource.getCreatedAt());
    }
}