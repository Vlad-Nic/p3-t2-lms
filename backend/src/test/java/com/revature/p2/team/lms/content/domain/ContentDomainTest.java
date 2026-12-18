package com.revature.p2.team.lms.content.domain;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

// Same-package tests can exercise protected JPA lifecycle callbacks directly.
// They verify in-memory entity contracts, not SQL constraints or Hibernate persistence.
class ContentDomainTest {
    private void assertAuditUpdatePreservesCreation(Object entity, Runnable update,
                                                    Instant created, java.util.function.Supplier<Instant> updated) {
        ReflectionTestUtils.setField(entity, "updatedAt", Instant.EPOCH);
        update.run();
        assertEquals(created, ReflectionTestUtils.getField(entity, "createdAt"));
        assertNotEquals(Instant.EPOCH, updated.get());
    }

    @Test
    void moduleRetainsCourseMetadataAndItsLessonCollection() {
        CourseModule module = new CourseModule(10L, "Original", "Description", 1, 7L);
        assertNull(module.getId());
        assertEquals(10L, module.getCourseId());
        assertEquals("Original", module.getTitle());
        assertEquals("Description", module.getDescription());
        assertEquals(1, module.getPosition());
        assertEquals(7L, module.getCreatedBy());
        assertTrue(module.getLessons().isEmpty());

        module.setCourseId(11L);
        module.setTitle("Updated");
        module.setDescription("Updated description");
        module.setPosition(2);
        Lesson child = new Lesson(module, "Child", "Description", 1, true, 7L);
        module.getLessons().add(child);
        assertEquals(11L, module.getCourseId());
        assertEquals("Updated", module.getTitle());
        assertEquals("Updated description", module.getDescription());
        assertEquals(2, module.getPosition());
        assertSame(child, module.getLessons().getFirst());
        assertSame(module, child.getModule());
    }

    @Test
    void moduleJpaConstructionAndAuditCallbacksInitializeAndPreserveDates() {
        CourseModule module = new CourseModule();
        assertNotNull(module.getLessons());
        assertNull(module.getCreatedAt());
        module.onCreate();
        Instant created = module.getCreatedAt();
        assertNotNull(created);
        assertEquals(created, module.getUpdatedAt());
        assertAuditUpdatePreservesCreation(module, module::onUpdate, created, module::getUpdatedAt);
    }

    @Test
    void lessonRetainsItsParentRequiredFlagAndResources() {
        CourseModule original = new CourseModule(10L, "Original", "", 1, 7L);
        CourseModule replacement = new CourseModule(10L, "Replacement", "", 2, 7L);
        Lesson lesson = new Lesson(original, "Intro", "Description", 1, true, 7L);
        assertNull(lesson.getId());
        assertSame(original, lesson.getModule());
        assertEquals("Intro", lesson.getTitle());
        assertEquals("Description", lesson.getDescription());
        assertEquals(1, lesson.getPosition());
        assertTrue(lesson.isRequired());
        assertEquals(7L, lesson.getCreatedBy());
        assertTrue(lesson.getResources().isEmpty());

        lesson.setModule(replacement);
        lesson.setTitle("Practice");
        lesson.setDescription("Exercise");
        lesson.setPosition(3);
        lesson.setRequired(false);
        assertSame(replacement, lesson.getModule());
        assertEquals("Practice", lesson.getTitle());
        assertEquals("Exercise", lesson.getDescription());
        assertEquals(3, lesson.getPosition());
        assertFalse(lesson.isRequired());
    }

    @Test
    void lessonJpaDefaultsAndAuditCallbacksAreConsistent() {
        Lesson lesson = new Lesson();
        assertTrue(lesson.isRequired());
        assertNotNull(lesson.getResources());
        lesson.onCreate();
        Instant created = lesson.getCreatedAt();
        assertNotNull(created);
        assertEquals(created, lesson.getUpdatedAt());
        assertAuditUpdatePreservesCreation(lesson, lesson::onUpdate, created, lesson::getUpdatedAt);
    }

    @Test
    void progressRetainsItsLearnerLessonAndCompletionState() {
        Lesson original = new Lesson();
        Lesson replacement = new Lesson();
        LearnerProgress progress = new LearnerProgress(7L, original, 7L);
        assertNull(progress.getId());
        assertEquals(7L, progress.getLearnerId());
        assertSame(original, progress.getLesson());
        assertEquals(7L, progress.getCreatedBy());
        assertEquals(ProgressStatus.NOT_STARTED, progress.getStatus());
        assertEquals(0, progress.getProgressPercent());

        Instant started = Instant.parse("2026-01-01T10:00:00Z");
        progress.setLearnerId(8L);
        progress.setLesson(replacement);
        progress.setStatus(ProgressStatus.COMPLETED);
        progress.setProgressPercent(100);
        progress.setStartedAt(started);
        progress.setCompletedAt(started.plusSeconds(60));
        assertEquals(8L, progress.getLearnerId());
        assertSame(replacement, progress.getLesson());
        assertEquals(ProgressStatus.COMPLETED, progress.getStatus());
        assertEquals(100, progress.getProgressPercent());
        assertEquals(started, progress.getStartedAt());
        assertEquals(started.plusSeconds(60), progress.getCompletedAt());
    }

    @Test
    void progressJpaDefaultsAndAuditCallbacksAreConsistent() {
        LearnerProgress progress = new LearnerProgress();
        assertEquals(ProgressStatus.NOT_STARTED, progress.getStatus());
        assertEquals(0, progress.getProgressPercent());
        progress.onCreate();
        Instant created = progress.getCreatedAt();
        assertNotNull(created);
        assertEquals(created, progress.getUpdatedAt());
        assertAuditUpdatePreservesCreation(progress, progress::onUpdate, created, progress::getUpdatedAt);
    }

    @Test
    void resourceRetainsItsReferenceMetadataAndCanBeEdited() {
        Lesson original = new Lesson();
        Lesson replacement = new Lesson();
        LearningResource resource = new LearningResource(
                original, "Worksheet", "Exercises", ResourceType.DOCUMENT,
                "/worksheet.pdf", "worksheet.pdf", "application/pdf", 1, 7L
        );
        assertNull(resource.getId());
        assertSame(original, resource.getLesson());
        assertEquals("Worksheet", resource.getTitle());
        assertEquals("Exercises", resource.getDescription());
        assertEquals(ResourceType.DOCUMENT, resource.getResourceType());
        assertEquals("/worksheet.pdf", resource.getResourceUrl());
        assertEquals("worksheet.pdf", resource.getFileName());
        assertEquals("application/pdf", resource.getMimeType());
        assertEquals(1, resource.getDisplayOrder());
        assertEquals(7L, resource.getCreatedBy());

        resource.setLesson(replacement);
        resource.setTitle("Video");
        resource.setDescription("Demonstration");
        resource.setResourceType(ResourceType.VIDEO);
        resource.setResourceUrl("/video.mp4");
        resource.setFileName("video.mp4");
        resource.setMimeType("video/mp4");
        resource.setDisplayOrder(2);
        assertSame(replacement, resource.getLesson());
        assertEquals("Video", resource.getTitle());
        assertEquals("Demonstration", resource.getDescription());
        assertEquals(ResourceType.VIDEO, resource.getResourceType());
        assertEquals("/video.mp4", resource.getResourceUrl());
        assertEquals("video.mp4", resource.getFileName());
        assertEquals("video/mp4", resource.getMimeType());
        assertEquals(2, resource.getDisplayOrder());
    }

    @Test
    void resourceJpaConstructionAndAuditCallbacksAreConsistent() {
        LearningResource resource = new LearningResource();
        assertNull(resource.getId());
        resource.onCreate();
        Instant created = resource.getCreatedAt();
        assertNotNull(created);
        assertEquals(created, resource.getUpdatedAt());
        assertAuditUpdatePreservesCreation(resource, resource::onUpdate, created, resource::getUpdatedAt);
    }
}


