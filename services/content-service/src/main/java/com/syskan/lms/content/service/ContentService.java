package com.syskan.lms.content.service;

import com.syskan.lms.content.common.dto.CourseProgressResponse;
import com.syskan.lms.content.common.dto.LessonContentResponse;
import com.syskan.lms.content.common.dto.ModuleResponse;
import com.syskan.lms.content.domain.CourseModule;
import com.syskan.lms.content.domain.LearnerProgress;
import com.syskan.lms.content.domain.LearningResource;
import com.syskan.lms.content.domain.Lesson;
import com.syskan.lms.content.domain.ResourceType;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ContentService {

    CourseModule createModule(UUID courseId, String title, String description, UUID createdBy);

    List<CourseModule> reorderModules(UUID courseId, List<UUID> orderedModuleIds);

    Lesson addLesson(UUID moduleId, String title, String description, boolean required, UUID createdBy);

    LearnerProgress updateProgress(UUID learnerId, UUID lessonId, Integer progressPercent);

    LearnerProgress markComplete(UUID learnerId, UUID lessonId);

    boolean isCourseComplete(UUID learnerId, UUID courseId);

    Optional<UUID> findCourseIdForLesson(UUID lessonId);

    List<ModuleResponse> getCourseContent(UUID courseId);

    CourseProgressResponse getCourseProgress(UUID learnerId, UUID courseId);

    LearningResource addResource(
        UUID lessonId,
        String title,
        String description,
        ResourceType resourceType,
        String resourceUrl,
        String fileName,
        String mimeType,
        UUID createdBy
    );

    CourseModule updateModule(UUID moduleId, String title, String description);

    void deleteModule(UUID moduleId);

    Lesson updateLesson(UUID lessonId, String title, String description, boolean required);

    void deleteLesson(UUID lessonId);
    
    LessonContentResponse getLessonContent(UUID lessonId);
}
