package com.syskan.lms.content;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.syskan.lms.content.api.ContentController;
import com.syskan.lms.content.common.dto.CourseProgressResponse;
import com.syskan.lms.content.common.dto.CreateLessonRequest;
import com.syskan.lms.content.common.dto.CreateModuleRequest;
import com.syskan.lms.content.common.dto.CreateResourceRequest;
import com.syskan.lms.content.common.dto.ModuleResponse;
import com.syskan.lms.content.common.dto.ProgressRequest;
import com.syskan.lms.content.common.dto.ReorderModulesRequest;
import com.syskan.lms.content.common.dto.UpdateLessonRequest;
import com.syskan.lms.content.common.dto.UpdateModuleRequest;
import com.syskan.lms.content.domain.CourseModule;
import com.syskan.lms.content.domain.LearnerProgress;
import com.syskan.lms.content.domain.LearningResource;
import com.syskan.lms.content.domain.Lesson;
import com.syskan.lms.content.domain.ProgressStatus;
import com.syskan.lms.content.domain.ResourceType;
import com.syskan.lms.content.infrastructure.EnrollmentClient;
import com.syskan.lms.content.security.ContentAccess;
import com.syskan.lms.content.service.ContentService;
import com.syskan.lms.content.common.exception.GlobalExceptionHandler;
import com.syskan.lms.content.common.exception.ResourceNotFoundException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ContentControllerTest {

    @Mock
    private ContentService contentService;

    @Mock
    private EnrollmentClient enrollmentClient;

    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    private UUID courseId;
    private UUID moduleId;
    private UUID lessonId;
    private UUID learnerId;
    private UUID createdBy;
    private UUID resourceId;
    private UUID progressId;

    @BeforeEach
    void setUp() {

        courseId = UUID.randomUUID();
        moduleId = UUID.randomUUID();
        lessonId = UUID.randomUUID();
        learnerId = UUID.randomUUID();
        createdBy = UUID.randomUUID();
        resourceId = UUID.randomUUID();
        progressId = UUID.randomUUID();

        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        ContentAccess contentAccess = mock(ContentAccess.class);

        ContentController controller = new ContentController(
                contentService,
                enrollmentClient,
                contentAccess
        );

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(
                        new MappingJackson2HttpMessageConverter(objectMapper)
                )
                .setValidator(validator)
                .build();

    }

    // --------------------------------------------------
    // Helpers
    // --------------------------------------------------

    private CourseModule buildModule() {

        CourseModule module = org.mockito.Mockito.mock(CourseModule.class);

        when(module.getId()).thenReturn(moduleId);
        when(module.getCourseId()).thenReturn(courseId);
        when(module.getTitle()).thenReturn("Module Title");
        when(module.getDescription()).thenReturn("Module Desc");
        when(module.getPosition()).thenReturn(1);
        when(module.getLessons()).thenReturn(Collections.emptyList());

        return module;

    }

    private Lesson buildLesson(CourseModule module) {

        Lesson lesson = org.mockito.Mockito.mock(Lesson.class);

        when(lesson.getId()).thenReturn(lessonId);
        when(lesson.getModule()).thenReturn(module);
        when(lesson.getTitle()).thenReturn("Lesson Title");
        when(lesson.getDescription()).thenReturn("Lesson Desc");
        when(lesson.getPosition()).thenReturn(1);
        when(lesson.isRequired()).thenReturn(true);
        when(lesson.getResources()).thenReturn(Collections.emptyList());

        return lesson;

    }

    private LearningResource buildResource() {

        LearningResource resource = org.mockito.Mockito.mock(LearningResource.class);

        when(resource.getId()).thenReturn(resourceId);
        when(resource.getTitle()).thenReturn("Resource Title");
        when(resource.getDescription()).thenReturn("Resource Desc");
        when(resource.getResourceType()).thenReturn(ResourceType.VIDEO);
        when(resource.getResourceUrl()).thenReturn("https://example.com/v");
        when(resource.getFileName()).thenReturn("video.mp4");
        when(resource.getMimeType()).thenReturn("video/mp4");
        when(resource.getDisplayOrder()).thenReturn(1);

        return resource;

    }

    private LearnerProgress buildProgress() {

        Lesson lesson = org.mockito.Mockito.mock(Lesson.class);
        when(lesson.getId()).thenReturn(lessonId);

        LearnerProgress progress = org.mockito.Mockito.mock(LearnerProgress.class);

        when(progress.getId()).thenReturn(progressId);
        when(progress.getLearnerId()).thenReturn(learnerId);
        when(progress.getLesson()).thenReturn(lesson);
        when(progress.getStatus()).thenReturn(ProgressStatus.COMPLETED);
        when(progress.getProgressPercent()).thenReturn(100);
        when(progress.getStartedAt()).thenReturn(Instant.parse("2026-01-01T10:00:00Z"));
        when(progress.getCompletedAt()).thenReturn(Instant.parse("2026-01-01T11:00:00Z"));

        return progress;

    }

    private String toJson(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    // --------------------------------------------------
    // 1. GET /courses/{courseId}/content
    // --------------------------------------------------

    @Test
    void getCourseContent_shouldReturnModules() throws Exception {

        ModuleResponse response = new ModuleResponse(
                moduleId, courseId, "M", "D", 1, Collections.emptyList());

        when(contentService.getCourseContent(courseId))
                .thenReturn(Collections.singletonList(response));

        mockMvc.perform(get("/api/v1/courses/{courseId}/content", courseId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(moduleId.toString()))
                .andExpect(jsonPath("$[0].title").value("M"));

        verify(contentService).getCourseContent(courseId);

    }
    

@Test
void updateModule_shouldReturn404WhenModuleDoesNotExist() throws Exception {

    String errorMessage = "Module not found: " + moduleId;

    when(contentService.updateModule(moduleId, "NewT", "NewD"))
            .thenThrow(new ResourceNotFoundException(errorMessage));

    UpdateModuleRequest request = new UpdateModuleRequest();
    request.setTitle("NewT");
    request.setDescription("NewD");

    mockMvc.perform(put("/api/v1/modules/{moduleId}", moduleId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(toJson(request)))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.status").value(404))
            .andExpect(jsonPath("$.error").value("Not Found"))
            .andExpect(jsonPath("$.message").value(errorMessage))
            .andExpect(jsonPath("$.timestamp").exists());

    verify(contentService).updateModule(moduleId, "NewT", "NewD");
}


    // --------------------------------------------------
    // 2. POST /courses/{courseId}/modules
    // --------------------------------------------------

    @Test
    void createModule_shouldReturn201WithModule() throws Exception {

        CourseModule module = buildModule();

        when(contentService.createModule(courseId, "Title", "Desc", createdBy))
                .thenReturn(module);

        CreateModuleRequest request = new CreateModuleRequest();
        request.setTitle("Title");
        request.setDescription("Desc");
        request.setCreatedBy(createdBy);

        mockMvc.perform(post("/api/v1/courses/{courseId}/modules", courseId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(moduleId.toString()))
                .andExpect(jsonPath("$.title").value("Module Title"));

        verify(contentService).createModule(courseId, "Title", "Desc", createdBy);

    }

    @Test
    void createModule_shouldReturn400WhenInvalid() throws Exception {

        CreateModuleRequest request = new CreateModuleRequest();

        mockMvc.perform(post("/api/v1/courses/{courseId}/modules", courseId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isBadRequest());

        verify(contentService, never()).createModule(any(), any(), any(), any());

    }

    // --------------------------------------------------
    // 3. PUT /courses/{courseId}/modules/reorder
    // --------------------------------------------------

    @Test
    void reorderModules_shouldReturn200WithReorderedModules() throws Exception {

        CourseModule module = buildModule();

        when(contentService.reorderModules(eq(courseId), anyList()))
                .thenReturn(Collections.singletonList(module));

        ReorderModulesRequest request = new ReorderModulesRequest();
        request.setOrderedModuleIds(Collections.singletonList(moduleId));

        mockMvc.perform(put("/api/v1/courses/{courseId}/modules/reorder", courseId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(moduleId.toString()))
                .andExpect(jsonPath("$[0].title").value("Module Title"));

        verify(contentService).reorderModules(eq(courseId), anyList());

    }

    // --------------------------------------------------
    // 4. POST /modules/{moduleId}/lessons
    // --------------------------------------------------

    @Test
    void addLesson_shouldReturn201WithLesson() throws Exception {

        CourseModule module = org.mockito.Mockito.mock(CourseModule.class);
        when(module.getId()).thenReturn(moduleId);

        Lesson lesson = org.mockito.Mockito.mock(Lesson.class);
        when(lesson.getId()).thenReturn(lessonId);
        when(lesson.getModule()).thenReturn(module);
        when(lesson.getTitle()).thenReturn("Lesson Title");
        when(lesson.getDescription()).thenReturn("Lesson Desc");
        when(lesson.getPosition()).thenReturn(1);
        when(lesson.isRequired()).thenReturn(true);
        when(lesson.getResources()).thenReturn(Collections.emptyList());

        when(contentService.addLesson(moduleId, "LT", "LD", true, createdBy))
                .thenReturn(lesson);

        CreateLessonRequest request = new CreateLessonRequest();
        request.setTitle("LT");
        request.setDescription("LD");
        request.setRequired(true);
        request.setCreatedBy(createdBy);

        mockMvc.perform(post("/api/v1/modules/{moduleId}/lessons", moduleId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(lessonId.toString()))
                .andExpect(jsonPath("$.title").value("Lesson Title"))
                .andExpect(jsonPath("$.moduleId").value(moduleId.toString()));

        verify(contentService).addLesson(moduleId, "LT", "LD", true, createdBy);

    }

    // --------------------------------------------------
    // 5. POST /lessons/{lessonId}/resources
    // --------------------------------------------------

    @Test
    void addResource_shouldReturn201WithResource() throws Exception {

        LearningResource resource = buildResource();

        when(contentService.addResource(
                lessonId,
                "RT",
                "RD",
                ResourceType.VIDEO,
                "https://example.com/v",
                "video.mp4",
                "video/mp4",
                createdBy
        )).thenReturn(resource);

        CreateResourceRequest request = new CreateResourceRequest();
        request.setTitle("RT");
        request.setDescription("RD");
        request.setResourceType(ResourceType.VIDEO);
        request.setResourceUrl("https://example.com/v");
        request.setFileName("video.mp4");
        request.setMimeType("video/mp4");
        request.setCreatedBy(createdBy);

        mockMvc.perform(post("/api/v1/lessons/{lessonId}/resources", lessonId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(resourceId.toString()))
                .andExpect(jsonPath("$.title").value("Resource Title"))
                .andExpect(jsonPath("$.resourceUrl").value("https://example.com/v"));

        verify(contentService).addResource(
                lessonId,
                "RT",
                "RD",
                ResourceType.VIDEO,
                "https://example.com/v",
                "video.mp4",
                "video/mp4",
                createdBy
        );

    }

    // --------------------------------------------------
    // 6. PUT /learners/{learnerId}/lessons/{lessonId}/progress
    // --------------------------------------------------

    @Test
    void updateProgress_shouldUpdateAndSynchronizeEnrollment() throws Exception {

        LearnerProgress progress = buildProgress();

        when(contentService.updateProgress(learnerId, lessonId, 100))
                .thenReturn(progress);
        when(contentService.findCourseIdForLesson(lessonId))
                .thenReturn(Optional.of(courseId));

        ProgressRequest request = new ProgressRequest();
        request.setProgressPercent(100);

        mockMvc.perform(put(
                        "/api/v1/learners/{learnerId}/lessons/{lessonId}/progress",
                        learnerId,
                        lessonId
                )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(progressId.toString()))
                .andExpect(jsonPath("$.lessonId").value(lessonId.toString()))
                .andExpect(jsonPath("$.progressPercent").value(100))
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        verify(contentService).updateProgress(learnerId, lessonId, 100);
        verify(contentService).findCourseIdForLesson(lessonId);
        verify(enrollmentClient).synchronizeCompletion(learnerId, courseId);

    }

    @Test
    void updateProgress_shouldNotSynchronizeWhenCourseIdMissing() throws Exception {

        LearnerProgress progress = buildProgress();

        when(contentService.updateProgress(learnerId, lessonId, 50))
                .thenReturn(progress);
        when(contentService.findCourseIdForLesson(lessonId))
                .thenReturn(Optional.empty());

        ProgressRequest request = new ProgressRequest();
        request.setProgressPercent(50);

        mockMvc.perform(put(
                        "/api/v1/learners/{learnerId}/lessons/{lessonId}/progress",
                        learnerId,
                        lessonId
                )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.progressPercent").value(100));

        verify(contentService).updateProgress(learnerId, lessonId, 50);
        verify(contentService).findCourseIdForLesson(lessonId);
        verify(enrollmentClient, never()).synchronizeCompletion(any(), any());

    }

    // --------------------------------------------------
    // 7. POST /learners/{learnerId}/lessons/{lessonId}/complete
    // --------------------------------------------------

    @Test
    void markComplete_shouldMarkAndSynchronize() throws Exception {

        LearnerProgress progress = buildProgress();

        when(contentService.markComplete(learnerId, lessonId))
                .thenReturn(progress);
        when(contentService.findCourseIdForLesson(lessonId))
                .thenReturn(Optional.of(courseId));

        mockMvc.perform(post(
                        "/api/v1/learners/{learnerId}/lessons/{lessonId}/complete",
                        learnerId,
                        lessonId
                ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(progressId.toString()))
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        verify(contentService).markComplete(learnerId, lessonId);
        verify(contentService).findCourseIdForLesson(lessonId);
        verify(enrollmentClient).synchronizeCompletion(learnerId, courseId);

    }

    @Test
    void markComplete_shouldNotSynchronizeWhenCourseIdMissing() throws Exception {

        LearnerProgress progress = buildProgress();

        when(contentService.markComplete(learnerId, lessonId))
                .thenReturn(progress);
        when(contentService.findCourseIdForLesson(lessonId))
                .thenReturn(Optional.empty());

        mockMvc.perform(post(
                        "/api/v1/learners/{learnerId}/lessons/{lessonId}/complete",
                        learnerId,
                        lessonId
                ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        verify(contentService).markComplete(learnerId, lessonId);
        verify(contentService).findCourseIdForLesson(lessonId);
        verify(enrollmentClient, never()).synchronizeCompletion(any(), any());

    }

    // --------------------------------------------------
    // 8. GET /learners/{learnerId}/courses/{courseId}/completion
    // --------------------------------------------------

    @Test
    void isCourseComplete_shouldReturnTrue() throws Exception {

        when(contentService.isCourseComplete(learnerId, courseId)).thenReturn(true);

        mockMvc.perform(get(
                        "/api/v1/learners/{learnerId}/courses/{courseId}/completion",
                        learnerId,
                        courseId
                ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(true));

        verify(contentService).isCourseComplete(learnerId, courseId);

    }

    @Test
    void isCourseComplete_shouldReturnFalse() throws Exception {

        when(contentService.isCourseComplete(learnerId, courseId)).thenReturn(false);

        mockMvc.perform(get(
                        "/api/v1/learners/{learnerId}/courses/{courseId}/completion",
                        learnerId,
                        courseId
                ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(false));

        verify(contentService).isCourseComplete(learnerId, courseId);

    }

    // --------------------------------------------------
    // 9. GET /learners/{learnerId}/courses/{courseId}/progress
    // --------------------------------------------------

    @Test
    void getCourseProgress_shouldReturnProgress() throws Exception {

        CourseProgressResponse response = new CourseProgressResponse(
                learnerId,
                courseId,
                50,
                false,
                Collections.emptyList()
        );

        when(contentService.getCourseProgress(learnerId, courseId))
                .thenReturn(response);

        mockMvc.perform(get(
                        "/api/v1/learners/{learnerId}/courses/{courseId}/progress",
                        learnerId,
                        courseId
                ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.learnerId").value(learnerId.toString()))
                .andExpect(jsonPath("$.courseId").value(courseId.toString()))
                .andExpect(jsonPath("$.completionPercent").value(50))
                .andExpect(jsonPath("$.completed").value(false));

        verify(contentService).getCourseProgress(learnerId, courseId);

    }

    // --------------------------------------------------
    // 10. PUT /modules/{moduleId}
    // --------------------------------------------------

    @Test
    void updateModule_shouldReturnUpdatedModule() throws Exception {

        CourseModule module = buildModule();

        when(contentService.updateModule(moduleId, "NewT", "NewD"))
                .thenReturn(module);

        UpdateModuleRequest request = new UpdateModuleRequest();
        request.setTitle("NewT");
        request.setDescription("NewD");

        mockMvc.perform(put("/api/v1/modules/{moduleId}", moduleId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(moduleId.toString()))
                .andExpect(jsonPath("$.title").value("Module Title"));

        verify(contentService).updateModule(moduleId, "NewT", "NewD");

    }

    // --------------------------------------------------
    // 11. DELETE /modules/{moduleId}
    // --------------------------------------------------

    @Test
    void deleteModule_shouldReturn204() throws Exception {

        mockMvc.perform(delete("/api/v1/modules/{moduleId}", moduleId))
                .andExpect(status().isNoContent());

        verify(contentService).deleteModule(moduleId);

    }

    // --------------------------------------------------
    // 12. PUT /lessons/{lessonId}
    // --------------------------------------------------

    @Test
    void updateLesson_shouldReturnUpdatedLesson() throws Exception {

        CourseModule module = org.mockito.Mockito.mock(CourseModule.class);
        when(module.getId()).thenReturn(moduleId);

        Lesson lesson = org.mockito.Mockito.mock(Lesson.class);
        when(lesson.getId()).thenReturn(lessonId);
        when(lesson.getModule()).thenReturn(module);
        when(lesson.getTitle()).thenReturn("Lesson Title");
        when(lesson.getDescription()).thenReturn("Lesson Desc");
        when(lesson.getPosition()).thenReturn(1);
        when(lesson.isRequired()).thenReturn(true);
        when(lesson.getResources()).thenReturn(Collections.emptyList());

        when(contentService.updateLesson(lessonId, "NewLT", "NewLD", true))
                .thenReturn(lesson);

        UpdateLessonRequest request = new UpdateLessonRequest();
        request.setTitle("NewLT");
        request.setDescription("NewLD");
        request.setRequired(true);

        mockMvc.perform(put("/api/v1/lessons/{lessonId}", lessonId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(lessonId.toString()))
                .andExpect(jsonPath("$.title").value("Lesson Title"))
                .andExpect(jsonPath("$.required").value(true));

        verify(contentService).updateLesson(lessonId, "NewLT", "NewLD", true);

    }

    // --------------------------------------------------
    // 13. DELETE /lessons/{lessonId}
    // --------------------------------------------------

    @Test
    void deleteLesson_shouldReturn204() throws Exception {

        mockMvc.perform(delete("/api/v1/lessons/{lessonId}", lessonId))
                .andExpect(status().isNoContent());

        verify(contentService).deleteLesson(lessonId);

    }

    // --------------------------------------------------
    // 14. Nested conversion: module -> lesson -> resource
    // --------------------------------------------------

    @Test
    void createModule_withNestedLessonAndResource_shouldConvertAllFields() throws Exception {

        CourseModule module = buildModule();
        Lesson lesson = buildLesson(module);
        LearningResource resource = buildResource();

        when(lesson.getResources()).thenReturn(Collections.singletonList(resource));
        when(module.getLessons()).thenReturn(Collections.singletonList(lesson));

        when(contentService.createModule(eq(courseId), eq("M"), eq("MD"), eq(createdBy)))
                .thenReturn(module);

        CreateModuleRequest request = new CreateModuleRequest();
        request.setTitle("M");
        request.setDescription("MD");
        request.setCreatedBy(createdBy);

        mockMvc.perform(post("/api/v1/courses/{courseId}/modules", courseId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lessons[0].id").value(lessonId.toString()))
                .andExpect(jsonPath("$.lessons[0].moduleId").value(moduleId.toString()))
                .andExpect(jsonPath("$.lessons[0].resources[0].id").value(resourceId.toString()))
                .andExpect(jsonPath("$.lessons[0].resources[0].title").value("Resource Title"))
                .andExpect(jsonPath("$.lessons[0].resources[0].resourceUrl")
                        .value("https://example.com/v"));

        verify(contentService).createModule(courseId, "M", "MD", createdBy);

    }

}