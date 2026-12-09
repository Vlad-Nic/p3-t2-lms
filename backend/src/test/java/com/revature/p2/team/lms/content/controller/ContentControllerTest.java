package com.revature.p2.team.lms.content.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;

import java.time.Instant;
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
import org.springframework.http.ResponseEntity;

import com.revature.p2.team.lms.content.domain.CourseModule;
import com.revature.p2.team.lms.content.domain.LearnerProgress;
import com.revature.p2.team.lms.content.domain.LearningResource;
import com.revature.p2.team.lms.content.domain.Lesson;
import com.revature.p2.team.lms.content.domain.ProgressStatus;
import com.revature.p2.team.lms.content.domain.ResourceType;
import com.revature.p2.team.lms.content.dto.CourseProgressResponse;
import com.revature.p2.team.lms.content.dto.CreateLessonRequest;
import com.revature.p2.team.lms.content.dto.CreateModuleRequest;
import com.revature.p2.team.lms.content.dto.CreateResourceRequest;
import com.revature.p2.team.lms.content.dto.LessonResponse;
import com.revature.p2.team.lms.content.dto.ModuleResponse;
import com.revature.p2.team.lms.content.dto.ProgressRequest;
import com.revature.p2.team.lms.content.dto.ProgressResponse;
import com.revature.p2.team.lms.content.dto.ReorderModulesRequest;
import com.revature.p2.team.lms.content.dto.ResourceResponse;
import com.revature.p2.team.lms.content.dto.UpdateLessonRequest;
import com.revature.p2.team.lms.content.dto.UpdateModuleRequest;
import com.revature.p2.team.lms.content.service.ContentService;
import com.revature.p2.team.lms.enrollment.service.EnrollmentCompletionService;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ContentControllerTest {

    private static final Long COURSE_ID = 10L;
    private static final Long MODULE_ID = 20L;
    private static final Long LESSON_ID = 30L;
    private static final Long LEARNER_ID = 40L;
    private static final Long USER_ID = 50L;

    @Mock
    private ContentService contentService;

    @Mock
    private EnrollmentCompletionService enrollmentCompletionService;

    @InjectMocks
    private ContentController controller;

    private CourseModule module;
    private Lesson lesson;
    private LearningResource resource;

    @BeforeEach
    void setUp() {
        // Build the entity graph up front (never inside another when(...) call).
        resource = mock(LearningResource.class);
        when(resource.getId()).thenReturn(1L);
        when(resource.getTitle()).thenReturn("Res");
        when(resource.getDescription()).thenReturn("ResDesc");
        when(resource.getResourceType()).thenReturn(ResourceType.values()[0]);
        when(resource.getResourceUrl()).thenReturn("http://x");
        when(resource.getFileName()).thenReturn("f.pdf");
        when(resource.getMimeType()).thenReturn("application/pdf");
        when(resource.getDisplayOrder()).thenReturn(1);

        module = mock(CourseModule.class);
        lesson = mock(Lesson.class);

        when(lesson.getId()).thenReturn(LESSON_ID);
        when(lesson.getModule()).thenReturn(module);
        when(lesson.getTitle()).thenReturn("Les");
        when(lesson.getDescription()).thenReturn("LesDesc");
        when(lesson.getPosition()).thenReturn(1);
        when(lesson.isRequired()).thenReturn(true);
        when(lesson.getResources()).thenReturn(List.of(resource));

        when(module.getId()).thenReturn(MODULE_ID);
        when(module.getCourseId()).thenReturn(COURSE_ID);
        when(module.getTitle()).thenReturn("Mod");
        when(module.getDescription()).thenReturn("ModDesc");
        when(module.getPosition()).thenReturn(1);
        when(module.getLessons()).thenReturn(List.of(lesson));
        when(contentService.findCourseIdForLesson(LESSON_ID)).thenReturn(Optional.of(COURSE_ID));
    }

    // ------------------------------------------------------------------
    // 1. getCourseContent
    // ------------------------------------------------------------------

    @Test
    void getCourseContent_returnsOkWithServiceBody() {
        ModuleResponse moduleResponse = new ModuleResponse(MODULE_ID, COURSE_ID, "Mod", "ModDesc", 1, List.of());
        List<ModuleResponse> expected = List.of(moduleResponse);
        when(contentService.getCourseContent(COURSE_ID)).thenReturn(expected);

        ResponseEntity<List<ModuleResponse>> response = controller.getCourseContent(COURSE_ID);

        assertEquals(200, response.getStatusCode().value());
        assertSame(expected, response.getBody());
    }

    // ------------------------------------------------------------------
    // 2. createModule
    // ------------------------------------------------------------------

    @Test
    void createModule_returns201WithConvertedBody() {
        CreateModuleRequest request = mock(CreateModuleRequest.class);
        when(request.getTitle()).thenReturn("Mod");
        when(request.getDescription()).thenReturn("ModDesc");
        when(request.getCreatedBy()).thenReturn(USER_ID);
        when(contentService.createModule(COURSE_ID, "Mod", "ModDesc", USER_ID)).thenReturn(module);

        ResponseEntity<ModuleResponse> response = controller.createModule(COURSE_ID, request);

        assertEquals(201, response.getStatusCode().value());
        assertNotNull(response.getBody());
        verify(contentService).createModule(COURSE_ID, "Mod", "ModDesc", USER_ID);
        verify(lesson).getResources();
        verify(resource).getFileName();
    }

    // ------------------------------------------------------------------
    // 3. reorderModules
    // ------------------------------------------------------------------

    @Test
    void reorderModules_returnsOkWithConvertedList() {
        ReorderModulesRequest request = mock(ReorderModulesRequest.class);
        List<Long> order = List.of(MODULE_ID);
        when(request.getOrderedModuleIds()).thenReturn(order);
        when(contentService.reorderModules(COURSE_ID, order)).thenReturn(List.of(module));

        ResponseEntity<List<ModuleResponse>> response = controller.reorderModules(COURSE_ID, request);

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().size());
        verify(contentService).reorderModules(COURSE_ID, order);
    }

    // ------------------------------------------------------------------
    // 4. addLesson
    // ------------------------------------------------------------------

    @Test
    void addLesson_returns201WithConvertedBody() {
        CreateLessonRequest request = mock(CreateLessonRequest.class);
        when(request.getTitle()).thenReturn("Les");
        when(request.getDescription()).thenReturn("LesDesc");
        when(request.isRequired()).thenReturn(true);
        when(request.getCreatedBy()).thenReturn(USER_ID);
        when(contentService.addLesson(MODULE_ID, "Les", "LesDesc", true, USER_ID)).thenReturn(lesson);

        ResponseEntity<LessonResponse> response = controller.addLesson(MODULE_ID, request);

        assertEquals(201, response.getStatusCode().value());
        assertNotNull(response.getBody());
        verify(contentService).addLesson(MODULE_ID, "Les", "LesDesc", true, USER_ID);
    }

    // ------------------------------------------------------------------
    // addResource
    // ------------------------------------------------------------------

    @Test
    void addResource_returns201WithConvertedBody() {
        ResourceType type = ResourceType.values()[0];
        CreateResourceRequest request = mock(CreateResourceRequest.class);
        when(request.getTitle()).thenReturn("Res");
        when(request.getDescription()).thenReturn("ResDesc");
        when(request.getResourceType()).thenReturn(type);
        when(request.getResourceUrl()).thenReturn("http://x");
        when(request.getFileName()).thenReturn("f.pdf");
        when(request.getMimeType()).thenReturn("application/pdf");
        when(request.getCreatedBy()).thenReturn(USER_ID);
        when(contentService.addResource(LESSON_ID, "Res", "ResDesc", type, "http://x", "f.pdf",
                "application/pdf", USER_ID)).thenReturn(resource);

        ResponseEntity<ResourceResponse> response = controller.addResource(LESSON_ID, request);

        assertEquals(201, response.getStatusCode().value());
        assertNotNull(response.getBody());
        verify(contentService).addResource(LESSON_ID, "Res", "ResDesc", type, "http://x", "f.pdf",
                "application/pdf", USER_ID);
    }

    // ------------------------------------------------------------------
    // 5. updateProgress
    // ------------------------------------------------------------------

    private LearnerProgress progressMock() {
        LearnerProgress progress = mock(LearnerProgress.class);
        when(progress.getId()).thenReturn(7L);
        when(progress.getLearnerId()).thenReturn(LEARNER_ID);
        when(progress.getLesson()).thenReturn(lesson);
        when(progress.getStatus()).thenReturn(ProgressStatus.IN_PROGRESS);
        when(progress.getProgressPercent()).thenReturn(50);
        when(progress.getStartedAt()).thenReturn(Instant.parse("2024-01-01T00:00:00Z"));
        when(progress.getCompletedAt()).thenReturn(null);
        return progress;
    }

    @Test
    void updateProgress_returnsOkWithConvertedBody() {
        ProgressRequest request = mock(ProgressRequest.class);
        when(request.getProgressPercent()).thenReturn(50);
        LearnerProgress progress = progressMock();
        when(contentService.updateProgress(LEARNER_ID, LESSON_ID, 50)).thenReturn(progress);

        ResponseEntity<ProgressResponse> response = controller.updateProgress(LEARNER_ID, LESSON_ID, request);

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        verify(contentService).updateProgress(LEARNER_ID, LESSON_ID, 50);
        assertNull(progress.getCompletedAt());
    }

    // ------------------------------------------------------------------
    // 6. markComplete
    // ------------------------------------------------------------------

    @Test
    void markComplete_returnsOkWithConvertedBody() {
        LearnerProgress progress = progressMock();
        when(contentService.markComplete(LEARNER_ID, LESSON_ID)).thenReturn(progress);

        ResponseEntity<ProgressResponse> response = controller.markComplete(LEARNER_ID, LESSON_ID);

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        verify(contentService).markComplete(LEARNER_ID, LESSON_ID);
    }

    @Test
    void markComplete_synchronizesEnrollmentCompletionForTheLessonsCourse() {
        LearnerProgress progress = progressMock();
        when(contentService.markComplete(LEARNER_ID, LESSON_ID)).thenReturn(progress);

        controller.markComplete(LEARNER_ID, LESSON_ID);

        verify(enrollmentCompletionService).synchronizeCompletion(LEARNER_ID, COURSE_ID);
    }

    @Test
    void updateProgress_synchronizesEnrollmentCompletionForTheLessonsCourse() {
        ProgressRequest request = mock(ProgressRequest.class);
        when(request.getProgressPercent()).thenReturn(100);
        LearnerProgress progress = progressMock();
        when(contentService.updateProgress(LEARNER_ID, LESSON_ID, 100)).thenReturn(progress);

        controller.updateProgress(LEARNER_ID, LESSON_ID, request);

        verify(enrollmentCompletionService).synchronizeCompletion(LEARNER_ID, COURSE_ID);
    }

    @Test
    void markComplete_stillSucceedsWhenTheLearnerHasNoActiveEnrollment() {
        LearnerProgress progress = progressMock();
        when(contentService.markComplete(LEARNER_ID, LESSON_ID)).thenReturn(progress);
        doThrow(new AccessDeniedException("An active course enrollment is required."))
                .when(enrollmentCompletionService).synchronizeCompletion(LEARNER_ID, COURSE_ID);

        ResponseEntity<ProgressResponse> response = controller.markComplete(LEARNER_ID, LESSON_ID);

        assertEquals(200, response.getStatusCode().value());
    }

    @Test
    void markComplete_skipsSynchronizationWhenTheLessonHasNoCourse() {
        LearnerProgress progress = progressMock();
        when(contentService.findCourseIdForLesson(LESSON_ID)).thenReturn(Optional.empty());
        when(contentService.markComplete(LEARNER_ID, LESSON_ID)).thenReturn(progress);

        controller.markComplete(LEARNER_ID, LESSON_ID);

        verify(enrollmentCompletionService, never()).synchronizeCompletion(any(), any());
    }

    // ------------------------------------------------------------------
    // 7. isCourseComplete
    // ------------------------------------------------------------------

    @Test
    void isCourseComplete_returnsTrue() {
        when(contentService.isCourseComplete(LEARNER_ID, COURSE_ID)).thenReturn(true);

        ResponseEntity<Boolean> response = controller.isCourseComplete(LEARNER_ID, COURSE_ID);

        assertEquals(200, response.getStatusCode().value());
        assertEquals(Boolean.TRUE, response.getBody());
    }

    @Test
    void isCourseComplete_returnsFalse() {
        when(contentService.isCourseComplete(LEARNER_ID, COURSE_ID)).thenReturn(false);

        ResponseEntity<Boolean> response = controller.isCourseComplete(LEARNER_ID, COURSE_ID);

        assertEquals(200, response.getStatusCode().value());
        assertEquals(Boolean.FALSE, response.getBody());
    }

    // ------------------------------------------------------------------
    // getCourseProgress
    // ------------------------------------------------------------------

    @Test
    void getCourseProgress_returnsOkWithServiceBody() {
        CourseProgressResponse expected = new CourseProgressResponse(LEARNER_ID, COURSE_ID, 50, false, List.of());
        when(contentService.getCourseProgress(LEARNER_ID, COURSE_ID)).thenReturn(expected);

        ResponseEntity<CourseProgressResponse> response = controller.getCourseProgress(LEARNER_ID, COURSE_ID);

        assertEquals(200, response.getStatusCode().value());
        assertSame(expected, response.getBody());
    }

    // ------------------------------------------------------------------
    // updateModule
    // ------------------------------------------------------------------

    @Test
    void updateModule_returnsOkWithConvertedBody() {
        UpdateModuleRequest request = mock(UpdateModuleRequest.class);
        when(request.getTitle()).thenReturn("New");
        when(request.getDescription()).thenReturn("NewDesc");
        when(contentService.updateModule(MODULE_ID, "New", "NewDesc")).thenReturn(module);

        ResponseEntity<ModuleResponse> response = controller.updateModule(MODULE_ID, request);

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        verify(contentService).updateModule(MODULE_ID, "New", "NewDesc");
    }

    // ------------------------------------------------------------------
    // deleteModule
    // ------------------------------------------------------------------

    @Test
    void deleteModule_returnsNoContent() {
        ResponseEntity<Void> response = controller.deleteModule(MODULE_ID);

        assertEquals(204, response.getStatusCode().value());
        assertNull(response.getBody());
        verify(contentService).deleteModule(MODULE_ID);
    }

    // ------------------------------------------------------------------
    // updateLesson
    // ------------------------------------------------------------------

    @Test
    void updateLesson_returnsOkWithConvertedBody() {
        UpdateLessonRequest request = mock(UpdateLessonRequest.class);
        when(request.getTitle()).thenReturn("New");
        when(request.getDescription()).thenReturn("NewDesc");
        when(request.isRequired()).thenReturn(false);
        when(contentService.updateLesson(LESSON_ID, "New", "NewDesc", false)).thenReturn(lesson);

        ResponseEntity<LessonResponse> response = controller.updateLesson(LESSON_ID, request);

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        verify(contentService).updateLesson(LESSON_ID, "New", "NewDesc", false);
    }

    // ------------------------------------------------------------------
    // deleteLesson
    // ------------------------------------------------------------------

    @Test
    void deleteLesson_returnsNoContent() {
        ResponseEntity<Void> response = controller.deleteLesson(LESSON_ID);

        assertEquals(204, response.getStatusCode().value());
        assertNull(response.getBody());
        verify(contentService).deleteLesson(LESSON_ID);
    }
}
