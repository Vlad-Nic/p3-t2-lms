
package com.syskan.lms.content;

import com.syskan.lms.content.common.dto.CourseProgressResponse;
import com.syskan.lms.content.common.dto.LessonContentResponse;
import com.syskan.lms.content.common.dto.ModuleResponse;
import com.syskan.lms.content.common.exception.InvalidOperationException;
import com.syskan.lms.content.common.exception.ResourceNotFoundException;
import com.syskan.lms.content.domain.CourseModule;
import com.syskan.lms.content.domain.LearnerProgress;
import com.syskan.lms.content.domain.LearningResource;
import com.syskan.lms.content.domain.Lesson;
import com.syskan.lms.content.domain.ProgressStatus;
import com.syskan.lms.content.domain.ResourceType;
import com.syskan.lms.content.infrastructure.ContentEventPublisher;
import com.syskan.lms.content.infrastructure.CourseModuleRepository;
import com.syskan.lms.content.infrastructure.LearnerProgressRepository;
import com.syskan.lms.content.infrastructure.LearningResourceRepository;
import com.syskan.lms.content.infrastructure.LessonRepository;
import com.syskan.lms.content.service.ContentServiceImpl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ContentServiceImplTest {

    @Mock
    private CourseModuleRepository courseModuleRepository;

    @Mock
    private LessonRepository lessonRepository;

    @Mock
    private LearnerProgressRepository learnerProgressRepository;

    @Mock
    private LearningResourceRepository learningResourceRepository;

    @Mock
    private ContentEventPublisher contentEventPublisher;

    @InjectMocks
    private ContentServiceImpl contentService;

    private UUID courseId;
    private UUID moduleId;
    private UUID lessonId;
    private UUID learnerId;
    private UUID createdBy;
    private UUID resourceId;

    @BeforeEach
    void setUp() {
        courseId = UUID.randomUUID();
        moduleId = UUID.randomUUID();
        lessonId = UUID.randomUUID();
        learnerId = UUID.randomUUID();
        createdBy = UUID.randomUUID();
        resourceId = UUID.randomUUID();
    }

    // --------------------------------------------------
    // HELPER METHODS
    // --------------------------------------------------

    private Lesson mockLessonWithModule() {
        CourseModule module = mock(CourseModule.class);
        when(module.getCourseId()).thenReturn(courseId);

        Lesson lesson = mock(Lesson.class);
        when(lesson.getModule()).thenReturn(module);

        return lesson;
    }

    // --------------------------------------------------
    // 1. createModule
    // --------------------------------------------------

    @Test
    void createModule_shouldCreateWithNextPosition() {
        when(courseModuleRepository.countByCourseId(courseId)).thenReturn(2L);

        CourseModule saved = new CourseModule(courseId, "Title", "Desc", 3, createdBy);
        when(courseModuleRepository.save(any(CourseModule.class))).thenReturn(saved);

        CourseModule result = contentService.createModule(courseId, "Title", "Desc", createdBy);

        assertNotNull(result);
        assertEquals(3, result.getPosition());
        verify(courseModuleRepository).countByCourseId(courseId);
        verify(courseModuleRepository).save(any(CourseModule.class));
    }

    // --------------------------------------------------
    // 2. reorderModules
    // --------------------------------------------------

    @Test
    void reorderModules_shouldThrowWhenOrderingSizeMismatch() {
        CourseModule m1 = new CourseModule(courseId, "M1", "D1", 1, createdBy);

        when(courseModuleRepository.findAllByCourseIdOrderByPositionAsc(courseId))
                .thenReturn(Collections.singletonList(m1));

        assertThrows(IllegalArgumentException.class,
                () -> contentService.reorderModules(
                        courseId,
                        Arrays.asList(UUID.randomUUID(), UUID.randomUUID())));
    }

    @Test
    void reorderModules_shouldThrowWhenOrderingIsNull() {
        CourseModule m1 = new CourseModule(courseId, "M1", "D1", 1, createdBy);

        when(courseModuleRepository.findAllByCourseIdOrderByPositionAsc(courseId))
                .thenReturn(Collections.singletonList(m1));

        assertThrows(IllegalArgumentException.class,
                () -> contentService.reorderModules(courseId, null));
    }

    @Test
    void reorderModules_shouldThrowWhenInvalidIdsOrDuplicates() {
        UUID id1 = UUID.randomUUID();

        CourseModule m1 = new CourseModule(courseId, "M1", "D1", 1, createdBy);

        when(courseModuleRepository.findAllByCourseIdOrderByPositionAsc(courseId))
                .thenReturn(Collections.singletonList(m1));

        assertThrows(IllegalArgumentException.class,
                () -> contentService.reorderModules(courseId, Arrays.asList(id1, id1)));
    }

    // --------------------------------------------------
    // 3. addLesson
    // --------------------------------------------------

    @Test
    void addLesson_shouldCreateLessonWithNextPosition() {
        CourseModule module = new CourseModule(courseId, "M", "D", 1, createdBy);

        when(courseModuleRepository.findById(moduleId)).thenReturn(Optional.of(module));
        when(lessonRepository.countByModule_Id(moduleId)).thenReturn(1L);

        Lesson saved = new Lesson(module, "L", "D", 2, true, createdBy);
        when(lessonRepository.save(any(Lesson.class))).thenReturn(saved);

        Lesson result = contentService.addLesson(moduleId, "L", "D", true, createdBy);

        assertNotNull(result);
        assertEquals(2, result.getPosition());
        verify(lessonRepository).save(any(Lesson.class));
    }

    @Test
    void addLesson_shouldThrowWhenModuleNotFound() {
        when(courseModuleRepository.findById(moduleId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> contentService.addLesson(moduleId, "L", "D", true, createdBy));
    }

    // --------------------------------------------------
    // 4. updateProgress
    // --------------------------------------------------

    @Test
    void updateProgress_shouldThrowWhenPercentNull() {
        assertThrows(InvalidOperationException.class,
                () -> contentService.updateProgress(learnerId, lessonId, null));
    }

    @Test
    void updateProgress_shouldThrowWhenPercentBelowZero() {
        assertThrows(InvalidOperationException.class,
                () -> contentService.updateProgress(learnerId, lessonId, -1));
    }

    @Test
    void updateProgress_shouldThrowWhenPercentAbove100() {
        assertThrows(InvalidOperationException.class,
                () -> contentService.updateProgress(learnerId, lessonId, 101));
    }

    @Test
    void updateProgress_shouldThrowWhenLessonNotFound() {
        when(lessonRepository.findById(lessonId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> contentService.updateProgress(learnerId, lessonId, 50));
    }

    @Test
    void updateProgress_shouldSetCompletedWhen100() {
        Lesson lesson = mockLessonWithModule();

        when(lessonRepository.findById(lessonId)).thenReturn(Optional.of(lesson));
        when(learnerProgressRepository.findByLearnerIdAndLesson_Id(learnerId, lessonId))
                .thenReturn(Optional.empty());
        when(learnerProgressRepository.save(any(LearnerProgress.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        LearnerProgress result = contentService.updateProgress(learnerId, lessonId, 100);

        assertEquals(ProgressStatus.COMPLETED, result.getStatus());
        assertEquals(100, result.getProgressPercent());
        assertNotNull(result.getStartedAt());
        assertNotNull(result.getCompletedAt());
    }

    @Test
    void updateProgress_shouldSetInProgressWhenPartial() {
        Lesson lesson = mockLessonWithModule();

        when(lessonRepository.findById(lessonId)).thenReturn(Optional.of(lesson));
        when(learnerProgressRepository.findByLearnerIdAndLesson_Id(learnerId, lessonId))
                .thenReturn(Optional.empty());
        when(learnerProgressRepository.save(any(LearnerProgress.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        LearnerProgress result = contentService.updateProgress(learnerId, lessonId, 50);

        assertEquals(ProgressStatus.IN_PROGRESS, result.getStatus());
        assertEquals(50, result.getProgressPercent());
        assertNotNull(result.getStartedAt());
        assertNull(result.getCompletedAt());
    }

    @Test
    void updateProgress_shouldSetNotStartedWhenZero() {
        Lesson lesson = mockLessonWithModule();

        when(lessonRepository.findById(lessonId)).thenReturn(Optional.of(lesson));
        when(learnerProgressRepository.findByLearnerIdAndLesson_Id(learnerId, lessonId))
                .thenReturn(Optional.empty());
        when(learnerProgressRepository.save(any(LearnerProgress.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        LearnerProgress result = contentService.updateProgress(learnerId, lessonId, 0);

        assertEquals(ProgressStatus.NOT_STARTED, result.getStatus());
        assertEquals(0, result.getProgressPercent());
        assertNull(result.getStartedAt());
        assertNull(result.getCompletedAt());
    }

    @Test
    void updateProgress_shouldPreserveExistingStartedAtOnComplete() {
        Lesson lesson = mockLessonWithModule();

        LearnerProgress existing = new LearnerProgress(learnerId, lesson, "actor");
        existing.setStartedAt(Instant.now().minusSeconds(100));

        when(lessonRepository.findById(lessonId)).thenReturn(Optional.of(lesson));
        when(learnerProgressRepository.findByLearnerIdAndLesson_Id(learnerId, lessonId))
                .thenReturn(Optional.of(existing));
        when(learnerProgressRepository.save(any(LearnerProgress.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        LearnerProgress result = contentService.updateProgress(learnerId, lessonId, 100);

        assertEquals(ProgressStatus.COMPLETED, result.getStatus());
        assertNotNull(result.getStartedAt());
        assertNotNull(result.getCompletedAt());
    }

    // --------------------------------------------------
    // 5. markComplete
    // --------------------------------------------------

    @Test
    void markComplete_shouldThrowWhenLessonNotFound() {
        when(lessonRepository.findById(lessonId)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> contentService.markComplete(learnerId, lessonId));
    }

    @Test
    void markComplete_shouldMarkNewProgressComplete() {
        Lesson lesson = mockLessonWithModule();

        when(lessonRepository.findById(lessonId)).thenReturn(Optional.of(lesson));
        when(learnerProgressRepository.findByLearnerIdAndLesson_Id(learnerId, lessonId))
                .thenReturn(Optional.empty());
        when(learnerProgressRepository.save(any(LearnerProgress.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        LearnerProgress result = contentService.markComplete(learnerId, lessonId);

        assertEquals(ProgressStatus.COMPLETED, result.getStatus());
        assertEquals(100, result.getProgressPercent());
        assertNotNull(result.getStartedAt());
        assertNotNull(result.getCompletedAt());
    }

    @Test
    void markComplete_shouldPreserveExistingTimestamps() {
        Lesson lesson = mockLessonWithModule();

        Instant started = Instant.now().minusSeconds(200);
        Instant completed = Instant.now().minusSeconds(100);

        LearnerProgress existing = new LearnerProgress(learnerId, lesson, "actor");
        existing.setStartedAt(started);
        existing.setCompletedAt(completed);

        when(lessonRepository.findById(lessonId)).thenReturn(Optional.of(lesson));
        when(learnerProgressRepository.findByLearnerIdAndLesson_Id(learnerId, lessonId))
                .thenReturn(Optional.of(existing));
        when(learnerProgressRepository.save(any(LearnerProgress.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        LearnerProgress result = contentService.markComplete(learnerId, lessonId);

        assertEquals(started, result.getStartedAt());
        assertEquals(completed, result.getCompletedAt());
    }

    // --------------------------------------------------
    // 6. findCourseIdForLesson
    // --------------------------------------------------

    @Test
    void findCourseIdForLesson_shouldDelegate() {
        when(lessonRepository.findCourseIdByLessonId(lessonId))
                .thenReturn(Optional.of(courseId));

        Optional<UUID> result = contentService.findCourseIdForLesson(lessonId);

        assertTrue(result.isPresent());
        assertEquals(courseId, result.get());
    }

    // --------------------------------------------------
    // 7. isCourseComplete
    // --------------------------------------------------

    @Test
    void isCourseComplete_shouldReturnFalseWhenNoRequiredLessons() {
        when(lessonRepository.findAllByModule_CourseIdAndRequiredTrue(courseId))
                .thenReturn(Collections.emptyList());

        assertFalse(contentService.isCourseComplete(learnerId, courseId));
    }

    @Test
    void isCourseComplete_shouldReturnTrueWhenAllRequiredCompleted() {
        Lesson l1 = mock(Lesson.class);
        when(l1.getId()).thenReturn(lessonId);

        when(lessonRepository.findAllByModule_CourseIdAndRequiredTrue(courseId))
                .thenReturn(Collections.singletonList(l1));

        LearnerProgress p = new LearnerProgress(learnerId, l1, "actor");
        p.setStatus(ProgressStatus.COMPLETED);

        when(learnerProgressRepository.findByLearnerIdAndLesson_Id(learnerId, lessonId))
                .thenReturn(Optional.of(p));

        assertTrue(contentService.isCourseComplete(learnerId, courseId));
    }

    @Test
    void isCourseComplete_shouldReturnFalseWhenProgressMissing() {
        Lesson l1 = mock(Lesson.class);
        when(l1.getId()).thenReturn(lessonId);

        when(lessonRepository.findAllByModule_CourseIdAndRequiredTrue(courseId))
                .thenReturn(Collections.singletonList(l1));

        when(learnerProgressRepository.findByLearnerIdAndLesson_Id(learnerId, lessonId))
                .thenReturn(Optional.empty());

        assertFalse(contentService.isCourseComplete(learnerId, courseId));
    }

    @Test
    void isCourseComplete_shouldReturnFalseWhenProgressNotCompleted() {
        Lesson l1 = mock(Lesson.class);
        when(l1.getId()).thenReturn(lessonId);

        when(lessonRepository.findAllByModule_CourseIdAndRequiredTrue(courseId))
                .thenReturn(Collections.singletonList(l1));

        LearnerProgress p = new LearnerProgress(learnerId, l1, "actor");
        p.setStatus(ProgressStatus.IN_PROGRESS);

        when(learnerProgressRepository.findByLearnerIdAndLesson_Id(learnerId, lessonId))
                .thenReturn(Optional.of(p));

        assertFalse(contentService.isCourseComplete(learnerId, courseId));
    }

    // --------------------------------------------------
    // 8. getCourseContent
    // --------------------------------------------------

    @Test
    void getCourseContent_shouldMapModulesLessonsResources() {
        CourseModule module = mock(CourseModule.class);
        when(module.getId()).thenReturn(moduleId);
        when(module.getCourseId()).thenReturn(courseId);
        when(module.getTitle()).thenReturn("M");
        when(module.getDescription()).thenReturn("D");
        when(module.getPosition()).thenReturn(1);

        Lesson lesson = mock(Lesson.class);
        when(lesson.getId()).thenReturn(lessonId);
        when(lesson.getModule()).thenReturn(module);
        when(lesson.getTitle()).thenReturn("L");
        when(lesson.getDescription()).thenReturn("LD");
        when(lesson.getPosition()).thenReturn(1);
        when(lesson.isRequired()).thenReturn(true);

        LearningResource resource = mock(LearningResource.class);
        when(resource.getId()).thenReturn(resourceId);
        when(resource.getTitle()).thenReturn("R");
        when(resource.getDescription()).thenReturn("RD");
        when(resource.getResourceType()).thenReturn(ResourceType.VIDEO);
        when(resource.getResourceUrl()).thenReturn("url");
        when(resource.getFileName()).thenReturn("file");
        when(resource.getMimeType()).thenReturn("video/mp4");
        when(resource.getDisplayOrder()).thenReturn(1);

        when(lesson.getResources()).thenReturn(Collections.singletonList(resource));
        when(module.getLessons()).thenReturn(Collections.singletonList(lesson));

        when(courseModuleRepository.findModulesWithLessonsByCourseId(courseId))
                .thenReturn(Collections.singletonList(module));

        List<ModuleResponse> result = contentService.getCourseContent(courseId);

        assertEquals(1, result.size());
        ModuleResponse mr = result.get(0);
    }

    // --------------------------------------------------
    // 9. getCourseProgress
    // --------------------------------------------------

    @Test
    void getCourseProgress_shouldComputeCompletionPercent() {
        Lesson requiredLesson = mock(Lesson.class);
        when(requiredLesson.getId()).thenReturn(lessonId);

        when(lessonRepository.findAllByModule_CourseIdAndRequiredTrue(courseId))
                .thenReturn(Collections.singletonList(requiredLesson));

        when(courseModuleRepository.findModulesWithLessonsByCourseId(courseId))
                .thenReturn(Collections.emptyList());

        when(learnerProgressRepository.findByLearnerIdAndLesson_Id(learnerId, lessonId))
                .thenReturn(Optional.empty());

        CourseProgressResponse response = contentService.getCourseProgress(learnerId, courseId);

        assertEquals(learnerId, response.getLearnerId());
        assertEquals(courseId, response.getCourseId());
        assertEquals(0, response.getCompletionPercent());
        assertFalse(response.isCompleted());
    }

    @Test
    void getCourseProgress_shouldReportCompleteWhenAllRequiredDone() {
        Lesson requiredLesson = mock(Lesson.class);
        when(requiredLesson.getId()).thenReturn(lessonId);

        when(lessonRepository.findAllByModule_CourseIdAndRequiredTrue(courseId))
                .thenReturn(Collections.singletonList(requiredLesson));

        when(courseModuleRepository.findModulesWithLessonsByCourseId(courseId))
                .thenReturn(Collections.emptyList());

        LearnerProgress done = new LearnerProgress(learnerId, requiredLesson, "actor");
        done.setStatus(ProgressStatus.COMPLETED);
        done.setProgressPercent(100);

        when(learnerProgressRepository.findByLearnerIdAndLesson_Id(learnerId, lessonId))
                .thenReturn(Optional.of(done));

        CourseProgressResponse response = contentService.getCourseProgress(learnerId, courseId);

        assertEquals(100, response.getCompletionPercent());
        assertTrue(response.isCompleted());
    }

    @Test
    void getCourseProgress_shouldReturnZeroWhenNoRequiredLessons() {
        when(lessonRepository.findAllByModule_CourseIdAndRequiredTrue(courseId))
                .thenReturn(Collections.emptyList());

        when(courseModuleRepository.findModulesWithLessonsByCourseId(courseId))
                .thenReturn(Collections.emptyList());

        CourseProgressResponse response = contentService.getCourseProgress(learnerId, courseId);

        assertEquals(0, response.getCompletionPercent());
        assertFalse(response.isCompleted());
        assertTrue(response.getLessonProgress().isEmpty());
    }

    // --------------------------------------------------
    // 10. addResource
    // --------------------------------------------------

    @Test
    void addResource_shouldThrowWhenLessonNotFound() {
        when(lessonRepository.findById(lessonId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> contentService.addResource(
                        lessonId, "T", "D", ResourceType.VIDEO, "url", "f", "m", createdBy));
    }

    @Test
    void addResource_shouldCreateWithNextDisplayOrder() {
        Lesson lesson = mock(Lesson.class);

        when(lessonRepository.findById(lessonId)).thenReturn(Optional.of(lesson));
        when(learningResourceRepository.countByLesson_Id(lessonId)).thenReturn(2L);
        when(learningResourceRepository.save(any(LearningResource.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        LearningResource result = contentService.addResource(
                lessonId, "T", "D", ResourceType.IMAGE, "url", "f", "application/pdf", createdBy);

        assertNotNull(result);
        assertEquals(3, result.getDisplayOrder());
        verify(learningResourceRepository).save(any(LearningResource.class));
    }

    // --------------------------------------------------
    // 11. updateModule
    // --------------------------------------------------

    @Test
    void updateModule_shouldThrowWhenNotFound() {
        when(courseModuleRepository.findById(moduleId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> contentService.updateModule(moduleId, "T", "D"));
    }

    @Test
    void updateModule_shouldUpdateAndReturnReloadedModule() {
        CourseModule existing = new CourseModule(courseId, "Old", "OldD", 1, createdBy);
        CourseModule reloaded = new CourseModule(courseId, "New", "NewD", 1, createdBy);

        when(courseModuleRepository.findById(moduleId)).thenReturn(Optional.of(existing));
        when(courseModuleRepository.findByIdWithLessons(moduleId)).thenReturn(Optional.of(reloaded));

        CourseModule result = contentService.updateModule(moduleId, "New", "NewD");

        assertEquals("New", result.getTitle());
        assertEquals("NewD", result.getDescription());
        verify(courseModuleRepository).save(existing);
    }

    @Test
    void updateModule_shouldThrowWhenReloadFails() {
        CourseModule existing = new CourseModule(courseId, "Old", "OldD", 1, createdBy);

        when(courseModuleRepository.findById(moduleId)).thenReturn(Optional.of(existing));
        when(courseModuleRepository.findByIdWithLessons(moduleId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> contentService.updateModule(moduleId, "New", "NewD"));
    }

    // --------------------------------------------------
    // 12. deleteModule
    // --------------------------------------------------

    @Test
    void deleteModule_shouldThrowWhenNotFound() {
        when(courseModuleRepository.findById(moduleId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> contentService.deleteModule(moduleId));
    }

    @Test
    void deleteModule_shouldDelete() {
        CourseModule existing = new CourseModule(courseId, "M", "D", 1, createdBy);

        when(courseModuleRepository.findById(moduleId)).thenReturn(Optional.of(existing));

        contentService.deleteModule(moduleId);

        verify(courseModuleRepository).delete(existing);
    }

    // --------------------------------------------------
    // 13. updateLesson
    // --------------------------------------------------

    @Test
    void updateLesson_shouldThrowWhenNotFound() {
        when(lessonRepository.findById(lessonId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> contentService.updateLesson(lessonId, "T", "D", true));
    }

    @Test
    void updateLesson_shouldUpdateAndReturnReloadedLesson() {
        CourseModule module = new CourseModule(courseId, "M", "D", 1, createdBy);

        Lesson existing = new Lesson(module, "Old", "OldD", 1, false, createdBy);
        Lesson reloaded = new Lesson(module, "New", "NewD", 1, true, createdBy);

        when(lessonRepository.findById(lessonId)).thenReturn(Optional.of(existing));
        when(lessonRepository.findByIdWithResources(lessonId)).thenReturn(Optional.of(reloaded));

        Lesson result = contentService.updateLesson(lessonId, "New", "NewD", true);

        assertEquals("New", result.getTitle());
        assertTrue(result.isRequired());
        verify(lessonRepository).save(existing);
    }

    @Test
    void updateLesson_shouldThrowWhenReloadFails() {
        CourseModule module = new CourseModule(courseId, "M", "D", 1, createdBy);

        Lesson existing = new Lesson(module, "Old", "OldD", 1, false, createdBy);

        when(lessonRepository.findById(lessonId)).thenReturn(Optional.of(existing));
        when(lessonRepository.findByIdWithResources(lessonId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> contentService.updateLesson(lessonId, "New", "NewD", true));
    }

    // --------------------------------------------------
    // 14. deleteLesson
    // --------------------------------------------------

    @Test
    void deleteLesson_shouldThrowWhenNotFound() {
        when(lessonRepository.findById(lessonId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> contentService.deleteLesson(lessonId));
    }

    @Test
    void deleteLesson_shouldDelete() {
        CourseModule module = new CourseModule(courseId, "M", "D", 1, createdBy);

        Lesson existing = new Lesson(module, "L", "D", 1, true, createdBy);

        when(lessonRepository.findById(lessonId)).thenReturn(Optional.of(existing));

        contentService.deleteLesson(lessonId);

        verify(lessonRepository).delete(existing);
    }
    
    @Test
    void reorderModules_shouldReorderAndSaveAll() {
        UUID id1 = UUID.randomUUID();
        UUID id2 = UUID.randomUUID();

        CourseModule m1 = new CourseModule(courseId, "M1", "D1", 1, createdBy);
        CourseModule m2 = new CourseModule(courseId, "M2", "D2", 2, createdBy);
        // Force IDs so we can build an ordered list that matches moduleMap.keySet()
        org.springframework.test.util.ReflectionTestUtils.setField(m1, "id", id1);
        org.springframework.test.util.ReflectionTestUtils.setField(m2, "id", id2);

        when(courseModuleRepository.findAllByCourseIdOrderByPositionAsc(courseId))
                .thenReturn(Arrays.asList(m1, m2));
        when(courseModuleRepository.saveAll(anyList()))
                .thenAnswer(inv -> inv.getArgument(0));

        List<CourseModule> result = contentService.reorderModules(
                courseId, Arrays.asList(id2, id1));

        assertEquals(2, result.size());
        // id2 now first -> position 1, id1 second -> position 2
        assertEquals(1, m2.getPosition());
        assertEquals(2, m1.getPosition());
        verify(courseModuleRepository).saveAll(anyList());
    }
    
 // --------------------------------------------------
 // 15. getLessonContent
 // --------------------------------------------------

 @Test
 void getLessonContent_shouldReturnLessonContent() {
     Lesson lesson = mock(Lesson.class);
     when(lesson.getId()).thenReturn(lessonId);
     when(lesson.getTitle()).thenReturn("Lesson Title");
     when(lesson.getDescription()).thenReturn("Lesson Description");
     when(lesson.getBodyText()).thenReturn("Lesson body text");

     when(lessonRepository.findById(lessonId)).thenReturn(Optional.of(lesson));

     LessonContentResponse response = contentService.getLessonContent(lessonId);

     assertNotNull(response);
     assertEquals(lessonId, response.getLessonId());
     assertEquals("Lesson Title", response.getTitle());
     assertEquals("Lesson Description", response.getDescription());
     assertEquals("Lesson body text", response.getBodyText());
 }

 @Test
 void getLessonContent_shouldThrowWhenLessonNotFound() {
     when(lessonRepository.findById(lessonId)).thenReturn(Optional.empty());

     assertThrows(ResourceNotFoundException.class,
             () -> contentService.getLessonContent(lessonId));
 }
}
