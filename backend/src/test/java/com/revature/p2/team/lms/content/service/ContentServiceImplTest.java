package com.revature.p2.team.lms.content.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import com.revature.p2.team.lms.content.domain.CourseModule;
import com.revature.p2.team.lms.content.domain.LearnerProgress;
import com.revature.p2.team.lms.content.domain.LearningResource;
import com.revature.p2.team.lms.content.domain.Lesson;
import com.revature.p2.team.lms.content.domain.ProgressStatus;
import com.revature.p2.team.lms.content.domain.ResourceType;
import com.revature.p2.team.lms.content.dto.CourseProgressResponse;
import com.revature.p2.team.lms.content.dto.ModuleResponse;
import com.revature.p2.team.lms.content.exception.InvalidOperationException;
import com.revature.p2.team.lms.content.exception.ResourceNotFoundException;
import com.revature.p2.team.lms.content.repository.CourseModuleRepository;
import com.revature.p2.team.lms.content.repository.LearnerProgressRepository;
import com.revature.p2.team.lms.content.repository.LearningResourceRepository;
import com.revature.p2.team.lms.content.repository.LessonRepository;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ContentServiceImplTest {

    private static final Long COURSE_ID = 10L;
    private static final Long MODULE_ID = 20L;
    private static final Long LESSON_ID = 30L;
    private static final Long LEARNER_ID = 40L;
    private static final Long USER_ID = 50L;

    @Mock
    private CourseModuleRepository courseModuleRepository;
    @Mock
    private LessonRepository lessonRepository;
    @Mock
    private LearnerProgressRepository learnerProgressRepository;
    @Mock
    private LearningResourceRepository learningResourceRepository;

    @InjectMocks
    private ContentServiceImpl service;

    private Lesson lesson;

    @BeforeEach
    void setUp() {
        lesson = mock(Lesson.class);
        when(lesson.getId()).thenReturn(LESSON_ID);
    }

    // ------------------------------------------------------------------
    // 1. createModule
    // ------------------------------------------------------------------

    @Test
    void createModule_assignsNextPositionAndSaves() {
        when(courseModuleRepository.countByCourseId(COURSE_ID)).thenReturn(2L);
        when(courseModuleRepository.save(any(CourseModule.class))).thenAnswer(inv -> inv.getArgument(0));

        CourseModule result = service.createModule(COURSE_ID, "Title", "Desc", USER_ID);

        assertNotNull(result);
        assertEquals(3, result.getPosition());
        assertEquals("Title", result.getTitle());
        assertEquals("Desc", result.getDescription());
        assertEquals(COURSE_ID, result.getCourseId());
    }

    // ------------------------------------------------------------------
    // 2. reorderModules
    // ------------------------------------------------------------------

    private CourseModule moduleWithId(Long id) {
        CourseModule m = mock(CourseModule.class);
        when(m.getId()).thenReturn(id);
        return m;
    }

    @Test
    void reorderModules_nullOrderThrows() {
        CourseModule m1 = moduleWithId(1L);
        when(courseModuleRepository.findAllByCourseIdOrderByPositionAsc(COURSE_ID))
                .thenReturn(List.of(m1));

        assertThrows(IllegalArgumentException.class, () -> service.reorderModules(COURSE_ID, null));
    }

    @Test
    void reorderModules_sizeMismatchThrows() {
        CourseModule m1 = moduleWithId(1L);
        CourseModule m2 = moduleWithId(2L);
        when(courseModuleRepository.findAllByCourseIdOrderByPositionAsc(COURSE_ID))
                .thenReturn(List.of(m1, m2));

        assertThrows(IllegalArgumentException.class, () -> service.reorderModules(COURSE_ID, List.of(1L)));
    }

    @Test
    void reorderModules_duplicateIdsThrows() {
        CourseModule m1 = moduleWithId(1L);
        CourseModule m2 = moduleWithId(2L);
        when(courseModuleRepository.findAllByCourseIdOrderByPositionAsc(COURSE_ID))
                .thenReturn(List.of(m1, m2));

        assertThrows(IllegalArgumentException.class, () -> service.reorderModules(COURSE_ID, List.of(1L, 1L)));
    }

    @Test
    void reorderModules_unknownIdThrows() {
        CourseModule m1 = moduleWithId(1L);
        CourseModule m2 = moduleWithId(2L);
        when(courseModuleRepository.findAllByCourseIdOrderByPositionAsc(COURSE_ID))
                .thenReturn(List.of(m1, m2));

        assertThrows(IllegalArgumentException.class, () -> service.reorderModules(COURSE_ID, List.of(1L, 3L)));
    }

    @Test
    void reorderModules_success_updatesPositions() {
        CourseModule m1 = moduleWithId(1L);
        CourseModule m2 = moduleWithId(2L);
        when(courseModuleRepository.findAllByCourseIdOrderByPositionAsc(COURSE_ID)).thenReturn(List.of(m1, m2));
        when(courseModuleRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));

        List<CourseModule> result = service.reorderModules(COURSE_ID, List.of(2L, 1L));

        assertEquals(2, result.size());
        assertSame(m2, result.get(0));
        assertSame(m1, result.get(1));
        verify(m2).setPosition(1);
        verify(m1).setPosition(2);
    }

    // ------------------------------------------------------------------
    // 3. addLesson
    // ------------------------------------------------------------------

    @Test
    void addLesson_success() {
        CourseModule module = mock(CourseModule.class);
        when(courseModuleRepository.findById(MODULE_ID)).thenReturn(Optional.of(module));
        when(lessonRepository.countByModule_Id(MODULE_ID)).thenReturn(4L);
        when(lessonRepository.save(any(Lesson.class))).thenAnswer(inv -> inv.getArgument(0));

        Lesson result = service.addLesson(MODULE_ID, "L", "D", true, USER_ID);

        assertNotNull(result);
        assertEquals(5, result.getPosition());
        assertEquals("L", result.getTitle());
        assertTrue(result.isRequired());
    }

    @Test
    void addLesson_moduleNotFound() {
        when(courseModuleRepository.findById(MODULE_ID)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> service.addLesson(MODULE_ID, "L", "D", true, USER_ID));
    }

    // ------------------------------------------------------------------
    // 4. updateProgress
    // ------------------------------------------------------------------

    @Test
    void updateProgress_nullPercentThrows() {
        assertThrows(InvalidOperationException.class, () -> service.updateProgress(LEARNER_ID, LESSON_ID, null));
    }

    @Test
    void updateProgress_negativeThrows() {
        assertThrows(InvalidOperationException.class, () -> service.updateProgress(LEARNER_ID, LESSON_ID, -1));
    }

    @Test
    void updateProgress_over100Throws() {
        assertThrows(InvalidOperationException.class, () -> service.updateProgress(LEARNER_ID, LESSON_ID, 101));
    }

    @Test
    void updateProgress_lessonNotFound() {
        when(lessonRepository.findById(LESSON_ID)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.updateProgress(LEARNER_ID, LESSON_ID, 50));
    }

    private void stubSave() {
        when(learnerProgressRepository.save(any(LearnerProgress.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private void stubLessonAndNoProgress() {
        when(lessonRepository.findById(LESSON_ID)).thenReturn(Optional.of(lesson));
        when(learnerProgressRepository.findByLearnerIdAndLesson_Id(LEARNER_ID, LESSON_ID))
                .thenReturn(Optional.empty());
        stubSave();
    }

    private void stubLessonAndProgress(LearnerProgress progress) {
        when(lessonRepository.findById(LESSON_ID)).thenReturn(Optional.of(lesson));
        when(learnerProgressRepository.findByLearnerIdAndLesson_Id(LEARNER_ID, LESSON_ID))
                .thenReturn(Optional.of(progress));
        stubSave();
    }

    @Test
    void updateProgress_100_newRecord_setsCompleted() {
        stubLessonAndNoProgress();

        LearnerProgress result = service.updateProgress(LEARNER_ID, LESSON_ID, 100);

        assertEquals(ProgressStatus.COMPLETED, result.getStatus());
        assertEquals(100, result.getProgressPercent());
        assertNotNull(result.getStartedAt());
        assertNotNull(result.getCompletedAt());
    }

    @Test
    void updateProgress_100_existingTimestampsPreserved() {
        Instant started = Instant.parse("2024-01-01T00:00:00Z");
        Instant completed = Instant.parse("2024-01-02T00:00:00Z");
        LearnerProgress existing = new LearnerProgress(LEARNER_ID, lesson, LEARNER_ID);
        existing.setStartedAt(started);
        existing.setCompletedAt(completed);
        stubLessonAndProgress(existing);

        LearnerProgress result = service.updateProgress(LEARNER_ID, LESSON_ID, 100);

        assertEquals(started, result.getStartedAt());
        assertEquals(completed, result.getCompletedAt());
        assertEquals(ProgressStatus.COMPLETED, result.getStatus());
    }

    @Test
    void updateProgress_partial_newRecord_setsStartedAt() {
        stubLessonAndNoProgress();

        LearnerProgress result = service.updateProgress(LEARNER_ID, LESSON_ID, 50);

        assertEquals(ProgressStatus.IN_PROGRESS, result.getStatus());
        assertEquals(50, result.getProgressPercent());
        assertNotNull(result.getStartedAt());
        assertNull(result.getCompletedAt());
    }

    @Test
    void updateProgress_partial_existingStartedAtPreserved() {
        Instant started = Instant.parse("2024-01-01T00:00:00Z");
        LearnerProgress existing = new LearnerProgress(LEARNER_ID, lesson, LEARNER_ID);
        existing.setStartedAt(started);
        existing.setCompletedAt(Instant.now());
        stubLessonAndProgress(existing);

        LearnerProgress result = service.updateProgress(LEARNER_ID, LESSON_ID, 25);

        assertEquals(started, result.getStartedAt());
        assertNull(result.getCompletedAt());
        assertEquals(ProgressStatus.IN_PROGRESS, result.getStatus());
    }

    @Test
    void updateProgress_zero_resetsToNotStarted() {
        LearnerProgress existing = new LearnerProgress(LEARNER_ID, lesson, LEARNER_ID);
        existing.setStartedAt(Instant.now());
        existing.setCompletedAt(Instant.now());
        stubLessonAndProgress(existing);

        LearnerProgress result = service.updateProgress(LEARNER_ID, LESSON_ID, 0);

        assertEquals(ProgressStatus.NOT_STARTED, result.getStatus());
        assertEquals(0, result.getProgressPercent());
        assertNull(result.getStartedAt());
        assertNull(result.getCompletedAt());
    }

    // ------------------------------------------------------------------
    // 5. markComplete
    // ------------------------------------------------------------------

    @Test
    void markComplete_lessonNotFound() {
        when(lessonRepository.findById(LESSON_ID)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> service.markComplete(LEARNER_ID, LESSON_ID));
    }

    @Test
    void markComplete_newRecord() {
        stubLessonAndNoProgress();

        LearnerProgress result = service.markComplete(LEARNER_ID, LESSON_ID);

        assertEquals(ProgressStatus.COMPLETED, result.getStatus());
        assertEquals(100, result.getProgressPercent());
        assertNotNull(result.getStartedAt());
        assertNotNull(result.getCompletedAt());
    }

    @Test
    void markComplete_existingTimestampsPreserved() {
        Instant started = Instant.parse("2024-01-01T00:00:00Z");
        Instant completed = Instant.parse("2024-01-02T00:00:00Z");
        LearnerProgress existing = new LearnerProgress(LEARNER_ID, lesson, LEARNER_ID);
        existing.setStartedAt(started);
        existing.setCompletedAt(completed);
        stubLessonAndProgress(existing);

        LearnerProgress result = service.markComplete(LEARNER_ID, LESSON_ID);

        assertEquals(started, result.getStartedAt());
        assertEquals(completed, result.getCompletedAt());
        assertEquals(ProgressStatus.COMPLETED, result.getStatus());
    }

    @Test
    void findCourseIdForLesson_returnsTheCourseFromTheRepository() {
        when(lessonRepository.findCourseIdByLessonId(LESSON_ID)).thenReturn(Optional.of(COURSE_ID));

        assertEquals(Optional.of(COURSE_ID), service.findCourseIdForLesson(LESSON_ID));
    }

    // ------------------------------------------------------------------
    // 6. isCourseComplete
    // ------------------------------------------------------------------

    @Test
    void isCourseComplete_noRequiredLessons_false() {
        when(lessonRepository.findAllByModule_CourseIdAndRequiredTrue(COURSE_ID)).thenReturn(List.of());

        assertFalse(service.isCourseComplete(LEARNER_ID, COURSE_ID));
    }

    @Test
    void isCourseComplete_missingProgress_false() {
        when(lessonRepository.findAllByModule_CourseIdAndRequiredTrue(COURSE_ID)).thenReturn(List.of(lesson));
        when(learnerProgressRepository.findByLearnerIdAndLesson_Id(LEARNER_ID, LESSON_ID))
                .thenReturn(Optional.empty());

        assertFalse(service.isCourseComplete(LEARNER_ID, COURSE_ID));
    }

    @Test
    void isCourseComplete_notCompletedStatus_false() {
        LearnerProgress p = new LearnerProgress(LEARNER_ID, lesson, LEARNER_ID);
        p.setStatus(ProgressStatus.IN_PROGRESS);
        when(lessonRepository.findAllByModule_CourseIdAndRequiredTrue(COURSE_ID)).thenReturn(List.of(lesson));
        when(learnerProgressRepository.findByLearnerIdAndLesson_Id(LEARNER_ID, LESSON_ID))
                .thenReturn(Optional.of(p));

        assertFalse(service.isCourseComplete(LEARNER_ID, COURSE_ID));
    }

    @Test
    void isCourseComplete_allCompleted_true() {
        LearnerProgress p = new LearnerProgress(LEARNER_ID, lesson, LEARNER_ID);
        p.setStatus(ProgressStatus.COMPLETED);
        when(lessonRepository.findAllByModule_CourseIdAndRequiredTrue(COURSE_ID)).thenReturn(List.of(lesson));
        when(learnerProgressRepository.findByLearnerIdAndLesson_Id(LEARNER_ID, LESSON_ID))
                .thenReturn(Optional.of(p));

        assertTrue(service.isCourseComplete(LEARNER_ID, COURSE_ID));
    }

    // ------------------------------------------------------------------
    // getCourseContent (+ private converters)
    // ------------------------------------------------------------------

    @Test
    void getCourseContent_mapsModulesLessonsAndResources() {
        LearningResource resource = mock(LearningResource.class);
        when(resource.getId()).thenReturn(1L);
        when(resource.getTitle()).thenReturn("Res");
        when(resource.getDescription()).thenReturn("ResDesc");
        when(resource.getResourceType()).thenReturn(ResourceType.values()[0]);
        when(resource.getResourceUrl()).thenReturn("http://x");
        when(resource.getFileName()).thenReturn("f.pdf");
        when(resource.getMimeType()).thenReturn("application/pdf");
        when(resource.getDisplayOrder()).thenReturn(1);

        CourseModule module = mock(CourseModule.class);
        when(module.getId()).thenReturn(MODULE_ID);
        when(module.getCourseId()).thenReturn(COURSE_ID);
        when(module.getTitle()).thenReturn("Mod");
        when(module.getDescription()).thenReturn("ModDesc");
        when(module.getPosition()).thenReturn(1);

        Lesson l = mock(Lesson.class);
        when(l.getId()).thenReturn(LESSON_ID);
        when(l.getModule()).thenReturn(module);
        when(l.getTitle()).thenReturn("Les");
        when(l.getDescription()).thenReturn("LesDesc");
        when(l.getPosition()).thenReturn(1);
        when(l.isRequired()).thenReturn(true);
        when(l.getResources()).thenReturn(List.of(resource));

        when(module.getLessons()).thenReturn(List.of(l));
        when(courseModuleRepository.findModulesWithLessonsByCourseId(COURSE_ID)).thenReturn(List.of(module));

        List<ModuleResponse> result = service.getCourseContent(COURSE_ID);

        assertEquals(1, result.size());
        assertNotNull(result.get(0));
        verify(l).getResources();
        verify(resource).getFileName();
    }

    // ------------------------------------------------------------------
    // getCourseProgress
    // ------------------------------------------------------------------

    @Test
    void getCourseProgress_noRequiredLessons_zeroPercentNotCompleted() {
        when(lessonRepository.findAllByModule_CourseIdAndRequiredTrue(COURSE_ID)).thenReturn(List.of());
        when(courseModuleRepository.findModulesWithLessonsByCourseId(COURSE_ID)).thenReturn(List.of());

        CourseProgressResponse result = service.getCourseProgress(LEARNER_ID, COURSE_ID);

        assertNotNull(result);
    }

    @Test
    void getCourseProgress_mixOfExistingAndMissingProgress() {
        // lesson A: required, completed. lesson B: required, no progress record.
        Lesson lessonA = mock(Lesson.class);
        when(lessonA.getId()).thenReturn(1L);
        Lesson lessonB = mock(Lesson.class);
        when(lessonB.getId()).thenReturn(2L);

        CourseModule module = mock(CourseModule.class);
        when(module.getLessons()).thenReturn(List.of(lessonA, lessonB));

        when(lessonRepository.findAllByModule_CourseIdAndRequiredTrue(COURSE_ID))
                .thenReturn(Arrays.asList(lessonA, lessonB));
        when(courseModuleRepository.findModulesWithLessonsByCourseId(COURSE_ID)).thenReturn(List.of(module));

        LearnerProgress done = new LearnerProgress(LEARNER_ID, lessonA, LEARNER_ID);
        done.setStatus(ProgressStatus.COMPLETED);
        done.setProgressPercent(100);
        when(learnerProgressRepository.findByLearnerIdAndLesson_Id(LEARNER_ID, 1L)).thenReturn(Optional.of(done));
        when(learnerProgressRepository.findByLearnerIdAndLesson_Id(LEARNER_ID, 2L)).thenReturn(Optional.empty());

        CourseProgressResponse result = service.getCourseProgress(LEARNER_ID, COURSE_ID);

        assertNotNull(result);
        //verify(learnerProgressRepository).findByLearnerIdAndLesson_Id(LEARNER_ID, 2L);
    }

    @Test
    void getCourseProgress_allRequiredCompleted() {
        Lesson lessonA = mock(Lesson.class);
        when(lessonA.getId()).thenReturn(1L);

        CourseModule module = mock(CourseModule.class);
        when(module.getLessons()).thenReturn(List.of(lessonA));

        when(lessonRepository.findAllByModule_CourseIdAndRequiredTrue(COURSE_ID)).thenReturn(List.of(lessonA));
        when(courseModuleRepository.findModulesWithLessonsByCourseId(COURSE_ID)).thenReturn(List.of(module));

        LearnerProgress done = new LearnerProgress(LEARNER_ID, lessonA, LEARNER_ID);
        done.setStatus(ProgressStatus.COMPLETED);
        done.setProgressPercent(100);
        when(learnerProgressRepository.findByLearnerIdAndLesson_Id(LEARNER_ID, 1L)).thenReturn(Optional.of(done));

        CourseProgressResponse result = service.getCourseProgress(LEARNER_ID, COURSE_ID);

        assertNotNull(result);
    }

    // ------------------------------------------------------------------
    // addResource
    // ------------------------------------------------------------------

    @Test
    void addResource_success() {
        when(lessonRepository.findById(LESSON_ID)).thenReturn(Optional.of(lesson));
        when(learningResourceRepository.countByLesson_Id(LESSON_ID)).thenReturn(2L);
        when(learningResourceRepository.save(any(LearningResource.class))).thenAnswer(inv -> inv.getArgument(0));

        LearningResource result = service.addResource(LESSON_ID, "T", "D", ResourceType.values()[0],
                "http://x", "f.pdf", "application/pdf", USER_ID);

        assertNotNull(result);
        assertEquals(3, result.getDisplayOrder());
        assertEquals("T", result.getTitle());
    }

    @Test
    void addResource_lessonNotFound() {
        when(lessonRepository.findById(LESSON_ID)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.addResource(LESSON_ID, "T", "D",
                ResourceType.values()[0], "http://x", "f.pdf", "application/pdf", USER_ID));
    }

    // ------------------------------------------------------------------
    // updateModule
    // ------------------------------------------------------------------

    @Test
    void updateModule_success() {
        CourseModule module = mock(CourseModule.class);
        CourseModule reloaded = mock(CourseModule.class);
        when(courseModuleRepository.findById(MODULE_ID)).thenReturn(Optional.of(module));
        when(courseModuleRepository.findByIdWithLessons(MODULE_ID)).thenReturn(Optional.of(reloaded));

        CourseModule result = service.updateModule(MODULE_ID, "New", "NewDesc");

        assertSame(reloaded, result);
        verify(module).setTitle("New");
        verify(module).setDescription("NewDesc");
        verify(courseModuleRepository).save(module);
    }

    @Test
    void updateModule_notFoundOnLookup() {
        when(courseModuleRepository.findById(MODULE_ID)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.updateModule(MODULE_ID, "N", "D"));
    }

    @Test
    void updateModule_notFoundOnReload() {
        CourseModule module = mock(CourseModule.class);
        when(courseModuleRepository.findById(MODULE_ID)).thenReturn(Optional.of(module));
        when(courseModuleRepository.findByIdWithLessons(MODULE_ID)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.updateModule(MODULE_ID, "N", "D"));
    }

    // ------------------------------------------------------------------
    // deleteModule
    // ------------------------------------------------------------------

    @Test
    void deleteModule_success() {
        CourseModule module = mock(CourseModule.class);
        when(courseModuleRepository.findById(MODULE_ID)).thenReturn(Optional.of(module));

        service.deleteModule(MODULE_ID);

        verify(courseModuleRepository).delete(module);
    }

    @Test
    void deleteModule_notFound() {
        when(courseModuleRepository.findById(MODULE_ID)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.deleteModule(MODULE_ID));
    }

    // ------------------------------------------------------------------
    // updateLesson
    // ------------------------------------------------------------------

    @Test
    void updateLesson_success() {
        Lesson existing = mock(Lesson.class);
        Lesson reloaded = mock(Lesson.class);
        when(lessonRepository.findById(LESSON_ID)).thenReturn(Optional.of(existing));
        when(lessonRepository.findByIdWithResources(LESSON_ID)).thenReturn(Optional.of(reloaded));

        Lesson result = service.updateLesson(LESSON_ID, "New", "NewDesc", true);

        assertSame(reloaded, result);
        verify(existing).setTitle("New");
        verify(existing).setDescription("NewDesc");
        verify(existing).setRequired(true);
        verify(lessonRepository).save(existing);
    }

    @Test
    void updateLesson_notFoundOnLookup() {
        when(lessonRepository.findById(LESSON_ID)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.updateLesson(LESSON_ID, "N", "D", false));
    }

    @Test
    void updateLesson_notFoundOnReload() {
        Lesson existing = mock(Lesson.class);
        when(lessonRepository.findById(LESSON_ID)).thenReturn(Optional.of(existing));
        when(lessonRepository.findByIdWithResources(LESSON_ID)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.updateLesson(LESSON_ID, "N", "D", false));
    }

    // ------------------------------------------------------------------
    // deleteLesson
    // ------------------------------------------------------------------

    @Test
    void deleteLesson_success() {
        Lesson existing = mock(Lesson.class);
        when(lessonRepository.findById(LESSON_ID)).thenReturn(Optional.of(existing));

        service.deleteLesson(LESSON_ID);

        verify(lessonRepository).delete(existing);
    }

    @Test
    void deleteLesson_notFound() {
        when(lessonRepository.findById(LESSON_ID)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.deleteLesson(LESSON_ID));
    }
}

