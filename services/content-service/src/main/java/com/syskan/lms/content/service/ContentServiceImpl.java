package com.syskan.lms.content.service;


import com.syskan.lms.content.common.dto.CourseProgressResponse;
import com.syskan.lms.content.common.dto.LessonContentResponse;
import com.syskan.lms.content.common.dto.LessonResponse;
import com.syskan.lms.content.common.dto.ModuleResponse;
import com.syskan.lms.content.common.dto.ProgressResponse;
import com.syskan.lms.content.common.dto.ResourceResponse;
import com.syskan.lms.content.common.exception.InvalidOperationException;
import com.syskan.lms.content.common.exception.ResourceNotFoundException;
import com.syskan.lms.content.domain.CourseModule;
import com.syskan.lms.content.domain.LearnerProgress;
import com.syskan.lms.content.domain.LearningResource;
import com.syskan.lms.content.domain.Lesson;
import com.syskan.lms.content.domain.ProgressStatus;
import com.syskan.lms.content.domain.ResourceType;
import com.syskan.lms.content.infrastructure.CourseModuleRepository;
import com.syskan.lms.content.infrastructure.LearnerProgressRepository;
import com.syskan.lms.content.infrastructure.LearningResourceRepository;
import com.syskan.lms.content.infrastructure.LessonRepository;
import com.syskan.lms.content.domain.event.CourseCompletedEvent;
import com.syskan.lms.content.domain.event.LessonAddedEvent;
import com.syskan.lms.content.domain.event.ModuleCreatedEvent;
import com.syskan.lms.content.domain.event.ProgressUpdatedEvent;
import com.syskan.lms.content.infrastructure.ContentEventPublisher;
import org.springframework.context.ApplicationEventPublisher;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional
public class ContentServiceImpl implements ContentService {

    private final CourseModuleRepository courseModuleRepository;
    private final LessonRepository lessonRepository;
    private final LearnerProgressRepository learnerProgressRepository;
    private final LearningResourceRepository learningResourceRepository;
    private final ContentEventPublisher contentEventPublisher;
    private final ApplicationEventPublisher applicationEventPublisher;

    // Constructor injection for repository dependencies
    public ContentServiceImpl(
    	    CourseModuleRepository courseModuleRepository,
    	    LessonRepository lessonRepository,
    	    LearnerProgressRepository learnerProgressRepository,
    	    LearningResourceRepository learningResourceRepository,
    	    ContentEventPublisher contentEventPublisher, ApplicationEventPublisher applicationEventPublisher
    	) {
    	    this.courseModuleRepository = courseModuleRepository;
    	    this.lessonRepository = lessonRepository;
    	    this.learnerProgressRepository = learnerProgressRepository;
    	    this.learningResourceRepository = learningResourceRepository;
    	    this.contentEventPublisher = contentEventPublisher;
    	    this.applicationEventPublisher = applicationEventPublisher;
    	}

    // --------------------------------------------------
    // 1. CREATE MODULE
    // --------------------------------------------------

    @Override
    public CourseModule createModule(UUID courseId, String title, String description, UUID createdBy) {

        // Determine the next available module position
        long moduleCount = courseModuleRepository.countByCourseId(courseId);

        Integer position = (int) moduleCount + 1;

        // Create the new module
        CourseModule module = new CourseModule(courseId, title, description, position, createdBy);

        // Save and return the module
        CourseModule saved = courseModuleRepository.save(module);

        contentEventPublisher.publishModuleCreated(
            new ModuleCreatedEvent(
                saved.getId(),
                saved.getCourseId(),
                saved.getTitle(),
                saved.getPosition(),
                createdBy,
                Instant.now()
            )
        );

        return saved;
    }

    // --------------------------------------------------
    // 2. REORDER MODULES
    // --------------------------------------------------

    @Override
    public List<CourseModule> reorderModules(UUID courseId, List<UUID> orderedModuleIds) {

        // Retrieve all modules belonging to the course
        List<CourseModule> modules = courseModuleRepository.findAllByCourseIdOrderByPositionAsc(courseId);

        // Verify that the supplied ordering contains every module exactly once
        if (orderedModuleIds == null || orderedModuleIds.size() != modules.size()) {

            throw new IllegalArgumentException("The ordering must include every course module.");
        }

        // Create a lookup map for existing modules
        Map<UUID, CourseModule> moduleMap = new HashMap<>();

        for (CourseModule module : modules) {
            moduleMap.put(module.getId(), module);
        }

        Set<UUID> requestedIds = new HashSet<>(orderedModuleIds);

        if (requestedIds.size() != orderedModuleIds.size() || !requestedIds.equals(moduleMap.keySet())) {

            throw new IllegalArgumentException("Invalid module IDs or duplicate module IDs.");
        }

        // Update module positions based on the requested order
        List<CourseModule> reorderedModules = new ArrayList<>();

        for (int i = 0; i < orderedModuleIds.size(); i++) {

            UUID moduleId = orderedModuleIds.get(i);

            CourseModule module = moduleMap.get(moduleId);

            module.setPosition(i + 1);

            reorderedModules.add(module);
        }

        // Persist the updated ordering
        return courseModuleRepository.saveAll(reorderedModules);
    }

    // --------------------------------------------------
    // 3. ADD LESSON
    // --------------------------------------------------

    @Override
    public Lesson addLesson(UUID moduleId, String title, String description, boolean required, UUID createdBy) {

        // Find the parent module
        CourseModule module = courseModuleRepository.findById(moduleId).orElseThrow(() -> new ResourceNotFoundException("Module not found: " + moduleId));

        // Determine the next lesson position
        long lessonCount = lessonRepository.countByModule_Id(moduleId);

        Integer position = (int) lessonCount + 1;

        // Create the lesson
        Lesson lesson = new Lesson(module, title, description, position, required, createdBy);

        // Save and return the lesson
        Lesson saved = lessonRepository.save(lesson);

        contentEventPublisher.publishLessonAdded(
            new LessonAddedEvent(
                saved.getId(),
                module.getId(),
                saved.getTitle(),
                saved.getPosition(),
                saved.isRequired(),
                createdBy,
                Instant.now()
            )
        );

        return saved;
    }

    // --------------------------------------------------
    // 4. UPDATE LEARNER PROGRESS
    // --------------------------------------------------

    @Override
    public LearnerProgress updateProgress(UUID learnerId, UUID lessonId, Integer progressPercent) {

        // Validate the progress percentage
        if (progressPercent == null || progressPercent < 0 || progressPercent > 100) {
            throw new InvalidOperationException("Progress must be between 0 and 100.");
        }

        // Verify that the lesson exists
        Lesson lesson = lessonRepository.findById(lessonId)
            .orElseThrow(() -> new ResourceNotFoundException("Lesson not found: " + lessonId));

        UUID courseId = lesson.getModule().getCourseId();
        boolean wasCourseComplete = isCourseComplete(learnerId, courseId);

        // Find an existing progress record or create one
        LearnerProgress progress = learnerProgressRepository
            .findByLearnerIdAndLesson_Id(learnerId, lessonId)
            .orElseGet(() -> new LearnerProgress(learnerId, lesson, learnerId.toString()));

        Instant now = Instant.now();

        progress.setProgressPercent(progressPercent);

        // Update the progress status
        if (progressPercent == 100) {
            progress.setStatus(ProgressStatus.COMPLETED);

            if (progress.getStartedAt() == null) {
                progress.setStartedAt(now);
            }

            if (progress.getCompletedAt() == null) {
                progress.setCompletedAt(now);
            }

        } else if (progressPercent > 0) {
            progress.setStatus(ProgressStatus.IN_PROGRESS);

            if (progress.getStartedAt() == null) {
                progress.setStartedAt(now);
            }

            progress.setCompletedAt(null);

        } else {
            progress.setStatus(ProgressStatus.NOT_STARTED);
            progress.setStartedAt(null);
            progress.setCompletedAt(null);
        }

        LearnerProgress saved = learnerProgressRepository.save(progress);

        ProgressUpdatedEvent event = new ProgressUpdatedEvent(
            learnerId,
            lessonId,
            courseId,
            saved.getProgressPercent(),
            saved.getStatus().name(),
            Instant.now()
        );

        contentEventPublisher.publishProgressUpdated(event);

        if (saved.getStatus() == ProgressStatus.COMPLETED) {
            contentEventPublisher.publishLessonCompleted(event);
        }

        boolean isCourseNowComplete = isCourseComplete(learnerId, courseId);

        if (!wasCourseComplete && isCourseNowComplete) {
            applicationEventPublisher.publishEvent(
                new CourseCompletedEvent(learnerId, courseId, Instant.now())
            );
        }

        return saved;
    }

    // --------------------------------------------------
    // 5. MARK LESSON COMPLETE
    // --------------------------------------------------

    @Override
    public LearnerProgress markComplete(UUID learnerId, UUID lessonId) {

        // Verify that the lesson exists
        Lesson lesson = lessonRepository.findById(lessonId)
            .orElseThrow(() -> new IllegalArgumentException("Lesson not found: " + lessonId));

        UUID courseId = lesson.getModule().getCourseId();
        boolean wasCourseComplete = isCourseComplete(learnerId, courseId);

        // Retrieve existing progress or create a new record
        LearnerProgress progress = learnerProgressRepository
            .findByLearnerIdAndLesson_Id(learnerId, lessonId)
            .orElseGet(() -> new LearnerProgress(learnerId, lesson, learnerId.toString()));

        Instant now = Instant.now();

        // Update completion information
        progress.setStatus(ProgressStatus.COMPLETED);
        progress.setProgressPercent(100);

        if (progress.getStartedAt() == null) {
            progress.setStartedAt(now);
        }

        if (progress.getCompletedAt() == null) {
            progress.setCompletedAt(now);
        }

        LearnerProgress saved = learnerProgressRepository.save(progress);

        ProgressUpdatedEvent event = new ProgressUpdatedEvent(
            learnerId,
            lessonId,
            courseId,
            saved.getProgressPercent(),
            saved.getStatus().name(),
            Instant.now()
        );

        contentEventPublisher.publishProgressUpdated(event);
        contentEventPublisher.publishLessonCompleted(event);

        boolean isCourseNowComplete = isCourseComplete(learnerId, courseId);

        if (!wasCourseComplete && isCourseNowComplete) {
            applicationEventPublisher.publishEvent(
                new CourseCompletedEvent(learnerId, courseId, Instant.now())
            );
        }

        return saved;
    }

    // --------------------------------------------------
    // 6. CHECK COURSE COMPLETION
    // --------------------------------------------------

    @Override
    @Transactional(readOnly = true)
    public Optional<UUID> findCourseIdForLesson(UUID lessonId) {
        return lessonRepository.findCourseIdByLessonId(lessonId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isCourseComplete(UUID learnerId, UUID courseId) {

        // Retrieve all required lessons in the course
        List<Lesson> requiredLessons = lessonRepository.findAllByModule_CourseIdAndRequiredTrue(courseId);

        // A course with no required lessons is not automatically considered completed
        if (requiredLessons.isEmpty()) {
            return false;
        }

        // Check that every required lesson is completed
        for (Lesson lesson : requiredLessons) {

            Optional<LearnerProgress> progress = learnerProgressRepository.findByLearnerIdAndLesson_Id(learnerId, lesson.getId());

            if (progress.isEmpty() || progress.get().getStatus() != ProgressStatus.COMPLETED) {

                return false;
            }
        }

        return true;
    }
    
    @Override
    @Transactional(readOnly = true)
    public List<ModuleResponse> getCourseContent(UUID courseId) {

        List<CourseModule> modules = courseModuleRepository.findModulesWithLessonsByCourseId(courseId);

        return modules.stream().map(this::convertToModuleResponse).toList();
    }

    private ModuleResponse convertToModuleResponse(CourseModule module) {

        List<LessonResponse> lessons = module.getLessons().stream().map(this::convertToLessonResponse).toList();

        return new ModuleResponse(module.getId(), module.getCourseId(), module.getTitle(), module.getDescription(), module.getPosition(), lessons);
    }

    private LessonResponse convertToLessonResponse(Lesson lesson) {

        List<ResourceResponse> resources = lesson.getResources().stream().map(this::convertToResourceResponse).toList();

        return new LessonResponse(lesson.getId(), lesson.getModule().getId(), lesson.getTitle(), lesson.getDescription(), lesson.getPosition(), lesson.isRequired(), resources);
    }

    private ResourceResponse convertToResourceResponse(LearningResource resource) {

        return new ResourceResponse(resource.getId(), resource.getTitle(), resource.getDescription(), resource.getResourceType(), resource.getResourceUrl(), resource.getFileName(), resource.getMimeType(), resource.getDisplayOrder());
    }
    
    @Override
    @Transactional(readOnly = true)
    public CourseProgressResponse getCourseProgress(UUID learnerId, UUID courseId) {

        List<Lesson> requiredLessons = lessonRepository.findAllByModule_CourseIdAndRequiredTrue(courseId);

        List<CourseModule> modules = courseModuleRepository.findModulesWithLessonsByCourseId(courseId);

        List<ProgressResponse> lessonProgress = modules.stream()
            .flatMap(module -> module.getLessons().stream())
            .map(lesson -> {
                LearnerProgress progress = learnerProgressRepository
                    .findByLearnerIdAndLesson_Id(learnerId, lesson.getId())
                    .orElseGet(() -> {
                        LearnerProgress empty = new LearnerProgress(learnerId, lesson, learnerId.toString());
                        empty.setStatus(ProgressStatus.NOT_STARTED);
                        empty.setProgressPercent(0);
                        return empty;
                    });

                return new ProgressResponse(progress.getId(), progress.getLearnerId(), lesson.getId(), progress.getStatus(), progress.getProgressPercent(), progress.getStartedAt(), progress.getCompletedAt());
            })
            .toList();

        long completedRequiredLessons = requiredLessons.stream()
            .filter(lesson -> learnerProgressRepository
                .findByLearnerIdAndLesson_Id(learnerId, lesson.getId())
                .map(progress -> progress.getStatus() == ProgressStatus.COMPLETED)
                .orElse(false))
            .count();

        int completionPercent = requiredLessons.isEmpty()
            ? 0
            : (int) ((completedRequiredLessons * 100) / requiredLessons.size());

        boolean completed = !requiredLessons.isEmpty() && completedRequiredLessons == requiredLessons.size();

        return new CourseProgressResponse(learnerId, courseId, completionPercent, completed, lessonProgress);
    }
    
    @Override
    public LearningResource addResource(
        UUID lessonId,
        String title,
        String description,
        ResourceType resourceType,
        String resourceUrl,
        String fileName,
        String mimeType,
        UUID createdBy
    ) {

        Lesson lesson = lessonRepository.findById(lessonId)
            .orElseThrow(() -> new ResourceNotFoundException("Lesson not found: " + lessonId));

        long resourceCount = learningResourceRepository.countByLesson_Id(lessonId);
        Integer displayOrder = (int) resourceCount + 1;

        LearningResource resource = new LearningResource(
            lesson,
            title,
            description,
            resourceType,
            resourceUrl,
            fileName,
            mimeType,
            displayOrder,
            createdBy
        );

        return learningResourceRepository.save(resource);
    }
    
    @Override
    public CourseModule updateModule(UUID moduleId, String title, String description) {

        CourseModule module = courseModuleRepository.findById(moduleId)
            .orElseThrow(() -> new ResourceNotFoundException("Module not found: " + moduleId));

        module.setTitle(title);
        module.setDescription(description);

        courseModuleRepository.save(module);

        return courseModuleRepository.findByIdWithLessons(moduleId)
        	    .orElseThrow(() -> new ResourceNotFoundException("Module not found: " + moduleId));
    }

    @Override
    public void deleteModule(UUID moduleId) {

        CourseModule module = courseModuleRepository.findById(moduleId)
            .orElseThrow(() -> new ResourceNotFoundException("Module not found: " + moduleId));

        courseModuleRepository.delete(module);
    }

    @Override
    public Lesson updateLesson(
        UUID lessonId,
        String title,
        String description,
        boolean required
    ) {

        Lesson lesson = lessonRepository.findById(lessonId)
            .orElseThrow(() -> new ResourceNotFoundException("Lesson not found: " + lessonId));

        lesson.setTitle(title);
        lesson.setDescription(description);
        lesson.setRequired(required);

        lessonRepository.save(lesson);

        return lessonRepository.findByIdWithResources(lessonId)
            .orElseThrow(() -> new ResourceNotFoundException("Lesson not found: " + lessonId));
    }

    @Override
    public void deleteLesson(UUID lessonId) {

        Lesson lesson = lessonRepository.findById(lessonId)
            .orElseThrow(() -> new ResourceNotFoundException("Lesson not found: " + lessonId));

        lessonRepository.delete(lesson);
    }
    
    @Override
    @Transactional(readOnly = true)
    public LessonContentResponse getLessonContent(UUID lessonId) {

        Lesson lesson = lessonRepository.findById(lessonId)
            .orElseThrow(() ->
                new ResourceNotFoundException(
                    "Lesson not found: " + lessonId
                )
            );

        return new LessonContentResponse(
            lesson.getId(),
            lesson.getTitle(),
            lesson.getDescription(),
            lesson.getBodyText()
        );
    }
}
