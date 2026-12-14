package com.revature.p3.lms.contentservice.service;

import com.revature.p3.lms.contentservice.api.dto.CourseProgressResponse;
import com.revature.p3.lms.contentservice.api.dto.ModuleResponse;
import com.revature.p3.lms.contentservice.domain.CourseModule;
import com.revature.p3.lms.contentservice.domain.LearnerProgress;
import com.revature.p3.lms.contentservice.domain.LearningResource;
import com.revature.p3.lms.contentservice.domain.Lesson;
import com.revature.p3.lms.contentservice.domain.ResourceType;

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
}
