package com.syskan.lms.content.api;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;

import com.syskan.lms.content.common.dto.CourseProgressResponse;
import com.syskan.lms.content.common.dto.CreateLessonRequest;
import com.syskan.lms.content.common.dto.CreateModuleRequest;
import com.syskan.lms.content.common.dto.CreateResourceRequest;
import com.syskan.lms.content.common.dto.LessonContentResponse;
import com.syskan.lms.content.common.dto.LessonResponse;
import com.syskan.lms.content.common.dto.ModuleResponse;
import com.syskan.lms.content.common.dto.ProgressRequest;
import com.syskan.lms.content.common.dto.ProgressResponse;
import com.syskan.lms.content.common.dto.ReorderModulesRequest;
import com.syskan.lms.content.common.dto.ResourceResponse;
import com.syskan.lms.content.common.dto.UpdateLessonRequest;
import com.syskan.lms.content.common.dto.UpdateModuleRequest;
import com.syskan.lms.content.domain.CourseModule;
import com.syskan.lms.content.domain.LearnerProgress;
import com.syskan.lms.content.domain.LearningResource;
import com.syskan.lms.content.domain.Lesson;
import com.syskan.lms.content.infrastructure.EnrollmentClient;
import com.syskan.lms.content.security.ContentAccess;
import com.syskan.lms.content.service.ContentService;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1")
public class ContentController {

    private final ContentService contentService;
    private final EnrollmentClient enrollmentClient;
    private final ContentAccess contentAccess;

    public ContentController(
            ContentService contentService,
            EnrollmentClient enrollmentClient,
            ContentAccess contentAccess
    ) {
        this.contentService = contentService;
        this.enrollmentClient = enrollmentClient;
        this.contentAccess = contentAccess;
    }

    // --------------------------------------------------
    // 1. GET COURSE CONTENT
    // --------------------------------------------------

    @PreAuthorize("hasAnyRole('LEARNER', 'TRAINER', 'ADMIN')")
    @GetMapping("/courses/{courseId}/content")
    public ResponseEntity<List<ModuleResponse>> getCourseContent(
            @PathVariable UUID courseId,
            JwtAuthenticationToken auth
    ) {
        contentAccess.requireCourseContentAccess(courseId, auth);
        return ResponseEntity.ok(contentService.getCourseContent(courseId));
    }

    // --------------------------------------------------
    // 2. CREATE MODULE
    // --------------------------------------------------

    @PreAuthorize("hasAnyRole('TRAINER', 'ADMIN')")
    @PostMapping("/courses/{courseId}/modules")
    public ResponseEntity<ModuleResponse> createModule(
            @PathVariable UUID courseId,
            @Valid @RequestBody CreateModuleRequest request,
            JwtAuthenticationToken auth
    ) {
        contentAccess.requireCourseManager(courseId, auth);

        CourseModule module = contentService.createModule(
                courseId,
                request.getTitle(),
                request.getDescription(),
                request.getCreatedBy()
        );

        return ResponseEntity.status(201).body(convertToModuleResponse(module));
    }

    // --------------------------------------------------
    // 3. REORDER MODULES
    // --------------------------------------------------

    @PreAuthorize("hasAnyRole('TRAINER', 'ADMIN')")
    @PutMapping("/courses/{courseId}/modules/reorder")
    public ResponseEntity<List<ModuleResponse>> reorderModules(
            @PathVariable UUID courseId,
            @Valid @RequestBody ReorderModulesRequest request,
            JwtAuthenticationToken auth
    ) {
        contentAccess.requireCourseManager(courseId, auth);

        List<CourseModule> modules = contentService.reorderModules(courseId, request.getOrderedModuleIds());

        List<ModuleResponse> response = modules.stream()
                .map(this::convertToModuleResponse)
                .collect(Collectors.toList());

        return ResponseEntity.ok(response);
    }

    // --------------------------------------------------
    // 4. ADD LESSON
    // --------------------------------------------------

    @PreAuthorize("hasAnyRole('TRAINER', 'ADMIN')")
    @PostMapping("/modules/{moduleId}/lessons")
    public ResponseEntity<LessonResponse> addLesson(
            @PathVariable UUID moduleId,
            @Valid @RequestBody CreateLessonRequest request,
            JwtAuthenticationToken auth
    ) {
        contentAccess.requireModuleManager(moduleId, auth);

        Lesson lesson = contentService.addLesson(
                moduleId,
                request.getTitle(),
                request.getDescription(),
                request.isRequired(),
                request.getCreatedBy()
        );

        return ResponseEntity.status(201).body(convertToLessonResponse(lesson));
    }

    @PreAuthorize("hasAnyRole('TRAINER', 'ADMIN')")
    @PostMapping("/lessons/{lessonId}/resources")
    public ResponseEntity<ResourceResponse> addResource(
            @PathVariable UUID lessonId,
            @Valid @RequestBody CreateResourceRequest request,
            JwtAuthenticationToken auth
    ) {
        contentAccess.requireLessonManager(lessonId, auth);

        LearningResource resource = contentService.addResource(
                lessonId,
                request.getTitle(),
                request.getDescription(),
                request.getResourceType(),
                request.getResourceUrl(),
                request.getFileName(),
                request.getMimeType(),
                request.getCreatedBy()
        );

        return ResponseEntity.status(201).body(convertToResourceResponse(resource));
    }

    // --------------------------------------------------
    // 5. UPDATE LEARNER PROGRESS
    // --------------------------------------------------

    @PreAuthorize("hasAnyRole('LEARNER', 'TRAINER', 'ADMIN')")
    @PutMapping("/learners/{learnerId}/lessons/{lessonId}/progress")
    public ResponseEntity<ProgressResponse> updateProgress(
            @PathVariable UUID learnerId,
            @PathVariable UUID lessonId,
            @Valid @RequestBody ProgressRequest request,
            JwtAuthenticationToken auth
    ) {
        UUID courseId = contentAccess.requireExistingLesson(lessonId);
        contentAccess.requireCourseViewAccess(learnerId, courseId, auth);

        LearnerProgress progress = contentService.updateProgress(learnerId, lessonId, request.getProgressPercent());
        synchronizeEnrollmentCompletion(learnerId, lessonId);

        return ResponseEntity.ok(convertToProgressResponse(progress));
    }

    // --------------------------------------------------
    // 6. MARK LESSON COMPLETE
    // --------------------------------------------------

    @PreAuthorize("hasAnyRole('LEARNER', 'TRAINER', 'ADMIN')")
    @PostMapping("/learners/{learnerId}/lessons/{lessonId}/complete")
    public ResponseEntity<ProgressResponse> markComplete(
            @PathVariable UUID learnerId,
            @PathVariable UUID lessonId,
            JwtAuthenticationToken auth
    ) {
        UUID courseId = contentAccess.requireExistingLesson(lessonId);
        contentAccess.requireCourseViewAccess(learnerId, courseId, auth);

        LearnerProgress progress = contentService.markComplete(learnerId, lessonId);
        synchronizeEnrollmentCompletion(learnerId, lessonId);

        return ResponseEntity.ok(convertToProgressResponse(progress));
    }

    // --------------------------------------------------
    // 7. CHECK COURSE COMPLETION
    // --------------------------------------------------

    @PreAuthorize("hasAnyRole('LEARNER', 'TRAINER', 'ADMIN')")
    @GetMapping("/learners/{learnerId}/courses/{courseId}/completion")
    public ResponseEntity<Boolean> isCourseComplete(
            @PathVariable UUID learnerId,
            @PathVariable UUID courseId,
            JwtAuthenticationToken auth
    ) {
        contentAccess.requireCourseViewAccess(learnerId, courseId, auth);

        boolean completed = contentService.isCourseComplete(learnerId, courseId);
        return ResponseEntity.ok(completed);
    }

    // --------------------------------------------------
    // 8. GET COURSE PROGRESS
    // --------------------------------------------------

    @PreAuthorize("hasAnyRole('LEARNER', 'TRAINER', 'ADMIN')")
    @GetMapping("/learners/{learnerId}/courses/{courseId}/progress")
    public ResponseEntity<CourseProgressResponse> getCourseProgress(
            @PathVariable UUID learnerId,
            @PathVariable UUID courseId,
            JwtAuthenticationToken auth
    ) {
        contentAccess.requireCourseViewAccess(learnerId, courseId, auth);
        return ResponseEntity.ok(contentService.getCourseProgress(learnerId, courseId));
    }

    // --------------------------------------------------
    // 9. UPDATE MODULE
    // --------------------------------------------------

    @PreAuthorize("hasAnyRole('TRAINER', 'ADMIN')")
    @PutMapping("/modules/{moduleId}")
    public ResponseEntity<ModuleResponse> updateModule(
            @PathVariable UUID moduleId,
            @Valid @RequestBody UpdateModuleRequest request,
            JwtAuthenticationToken auth
    ) {
        contentAccess.requireModuleManager(moduleId, auth);

        CourseModule module = contentService.updateModule(
                moduleId,
                request.getTitle(),
                request.getDescription()
        );

        return ResponseEntity.ok(convertToModuleResponse(module));
    }

    // --------------------------------------------------
    // 10. DELETE MODULE
    // --------------------------------------------------

    @PreAuthorize("hasAnyRole('TRAINER', 'ADMIN')")
    @DeleteMapping("/modules/{moduleId}")
    public ResponseEntity<Void> deleteModule(
            @PathVariable UUID moduleId,
            JwtAuthenticationToken auth
    ) {
        contentAccess.requireModuleManager(moduleId, auth);

        contentService.deleteModule(moduleId);

        return ResponseEntity.noContent().build();
    }

    // --------------------------------------------------
    // 11. UPDATE LESSON
    // --------------------------------------------------

    @PreAuthorize("hasAnyRole('TRAINER', 'ADMIN')")
    @PutMapping("/lessons/{lessonId}")
    public ResponseEntity<LessonResponse> updateLesson(
            @PathVariable UUID lessonId,
            @Valid @RequestBody UpdateLessonRequest request,
            JwtAuthenticationToken auth
    ) {
        contentAccess.requireLessonManager(lessonId, auth);

        Lesson lesson = contentService.updateLesson(
                lessonId,
                request.getTitle(),
                request.getDescription(),
                request.isRequired()
        );

        return ResponseEntity.ok(convertToLessonResponse(lesson));
    }

    // --------------------------------------------------
    // 12. DELETE LESSON
    // --------------------------------------------------

    @PreAuthorize("hasAnyRole('TRAINER', 'ADMIN')")
    @DeleteMapping("/lessons/{lessonId}")
    public ResponseEntity<Void> deleteLesson(
            @PathVariable UUID lessonId,
            JwtAuthenticationToken auth
    ) {
        contentAccess.requireLessonManager(lessonId, auth);

        contentService.deleteLesson(lessonId);

        return ResponseEntity.noContent().build();
    }

    // --------------------------------------------------
    // 13. INTERNAL LESSON CONTENT
    // --------------------------------------------------

    @GetMapping("/internal/lessons/{lessonId}/content")
    public ResponseEntity<LessonContentResponse> getLessonContent(
            @PathVariable UUID lessonId
    ) {
        return ResponseEntity.ok(contentService.getLessonContent(lessonId));
    }

    // --------------------------------------------------
    // HELPERS
    // --------------------------------------------------

    private ModuleResponse convertToModuleResponse(CourseModule module) {
        List<LessonResponse> lessons = module.getLessons().stream()
                .map(this::convertToLessonResponse)
                .collect(Collectors.toList());

        return new ModuleResponse(
                module.getId(),
                module.getCourseId(),
                module.getTitle(),
                module.getDescription(),
                module.getPosition(),
                lessons
        );
    }

    private LessonResponse convertToLessonResponse(Lesson lesson) {
        List<ResourceResponse> resources = lesson.getResources().stream()
                .map(this::convertToResourceResponse)
                .collect(Collectors.toList());

        return new LessonResponse(
                lesson.getId(),
                lesson.getModule().getId(),
                lesson.getTitle(),
                lesson.getDescription(),
                lesson.getPosition(),
                lesson.isRequired(),
                resources
        );
    }

    private ResourceResponse convertToResourceResponse(LearningResource resource) {
        return new ResourceResponse(
                resource.getId(),
                resource.getTitle(),
                resource.getDescription(),
                resource.getResourceType(),
                resource.getResourceUrl(),
                resource.getFileName(),
                resource.getMimeType(),
                resource.getDisplayOrder()
        );
    }

    private void synchronizeEnrollmentCompletion(UUID learnerId, UUID lessonId) {
        contentService.findCourseIdForLesson(lessonId).ifPresent(courseId -> {
            enrollmentClient.synchronizeCompletion(learnerId, courseId);
        });
    }

    private ProgressResponse convertToProgressResponse(LearnerProgress progress) {
        return new ProgressResponse(
                progress.getId(),
                progress.getLearnerId(),
                progress.getLesson().getId(),
                progress.getStatus(),
                progress.getProgressPercent(),
                progress.getStartedAt(),
                progress.getCompletedAt()
        );
    }
}

