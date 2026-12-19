package com.revature.p2.team.lms.content.service;

import com.revature.p2.team.lms.content.domain.CourseModule;
import com.revature.p2.team.lms.content.dto.CourseProgressResponse;
import com.revature.p2.team.lms.content.domain.LearnerProgress;
import com.revature.p2.team.lms.content.domain.Lesson;
import com.revature.p2.team.lms.content.dto.ModuleResponse;
import com.revature.p2.team.lms.content.domain.LearningResource;
import com.revature.p2.team.lms.content.domain.ResourceType;

import java.util.List;
import java.util.Optional;

public interface ContentService {

    // Create a new module within an existing course
    CourseModule createModule(Long courseId, String title, String description, Long createdBy);

    // Change the ordering of modules within a course
    List<CourseModule> reorderModules(Long courseId, List<Long> orderedModuleIds);

    // Add a lesson to an existing module
    Lesson addLesson(Long moduleId, String title, String description, boolean required, Long createdBy);

    // Update a learner's progress through a lesson
    LearnerProgress updateProgress(Long learnerId, Long lessonId, Integer progressPercent);

    // Mark a lesson as completed
    LearnerProgress markComplete(Long learnerId, Long lessonId);

    // Check whether all required course lessons are completed
    boolean isCourseComplete(Long learnerId, Long courseId);

    // Find the course a lesson belongs to
    Optional<Long> findCourseIdForLesson(Long lessonId);
    
    List<ModuleResponse> getCourseContent(Long courseId);
    
    CourseProgressResponse getCourseProgress(Long learnerId, Long courseId);
    
    LearningResource addResource(
    	    Long lessonId,
    	    String title,
    	    String description,
    	    ResourceType resourceType,
    	    String resourceUrl,
    	    String fileName,
    	    String mimeType,
    	    Long createdBy
    	);
    CourseModule updateModule(
    	    Long moduleId,
    	    String title,
    	    String description
    	);

    	void deleteModule(Long moduleId);

    	Lesson updateLesson(
    	    Long lessonId,
    	    String title,
    	    String description,
    	    boolean required
    	);

    	void deleteLesson(Long lessonId);

}
