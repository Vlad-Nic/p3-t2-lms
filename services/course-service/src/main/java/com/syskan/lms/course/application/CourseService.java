package com.syskan.lms.course.application;

import com.syskan.lms.course.domain.Category;
import com.syskan.lms.course.domain.Course;
import com.syskan.lms.course.infrastructure.CategoryRepository;
import com.syskan.lms.course.infrastructure.CourseRepository;
import com.syskan.lms.course.domain.CourseStatus;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// The use cases of course-service. Every public method:
//   1. runs in ONE database transaction (@Transactional),
//   2. lets the Course entity apply the rules (publish/archive),
//   3. returns a CourseResponse built inside that transaction, never the entity itself.
// Check ownership in the same transaction as each edit or lifecycle change.
@Service
@Transactional
public class CourseService {

    private final CourseRepository courses;
    private final CategoryRepository categories;
    private final CourseEventOutbox outbox;
    private final Clock clock;

    // Spring passes these in (constructor injection), so tests get the same real beans.
    public CourseService(CourseRepository courses, CategoryRepository categories,
                         CourseEventOutbox outbox, Clock clock) {
        this.courses = courses;
        this.categories = categories;
        this.outbox = outbox;
        this.clock = clock;
    }

    public CourseResponse createCourse(CourseActor actor, CreateCourseRequest request) {
        Course course = new Course(request.title(), request.description());
        if (request.categoryId() != null) {
            course.setCategory(findCategory(request.categoryId()));
        }
        course.setTrainerId(actor.trainerForDraft(request.trainerId()));
        course.setLevel(request.level());
        // saveAndFlush sends the INSERT now, so the returned version is the saved one (0).
        return CourseResponse.from(courses.saveAndFlush(course));
    }

    // readOnly = a small speed-up: Hibernate doesn't check the objects for changes.
    @Transactional(readOnly = true)
    public CourseResponse getCourse(UUID courseId) {
        return CourseResponse.from(findCourse(courseId));
    }

    // Published courses are visible to any authenticated reader. Draft and archived courses
    // are only visible to the assigned trainer or an admin (never to learners or other trainers).
    @Transactional(readOnly = true)
    public CourseResponse getCourse(CourseActor manager, UUID courseId) {
        Course course = findCourse(courseId);
        if (course.getStatus() != CourseStatus.PUBLISHED) {
            if (manager == null) {
                throw new CourseAccessException("FORBIDDEN", "Only the assigned trainer or an admin can view this course");
            }
            manager.requireOwner(course.getTrainerId());
        }
        return CourseResponse.from(course);
    }

    public CourseResponse publishCourse(CourseActor actor, UUID courseId) {
        Course course = ownedCourse(actor, courseId);
        course.publish(now());
        // Flush so the UPDATE runs (and version goes up), then record the outbox event in the same transaction.
        Course saved = courses.saveAndFlush(course);
        outbox.recordCoursePublished(saved);
        return CourseResponse.from(saved);
    }

    public CourseResponse archiveCourse(CourseActor actor, UUID courseId) {
        Course course = ownedCourse(actor, courseId);
        course.archive();
        Course saved = courses.saveAndFlush(course);
        outbox.recordCourseArchived(saved);
        return CourseResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public Page<CourseResponse> search(String query, UUID categoryId, Pageable page) {
        String title = query.strip();
        Page<Course> matches = categoryId == null
                ? courses.findByStatusAndTitleContainingIgnoreCase(CourseStatus.PUBLISHED, title, page)
                : courses.findByStatusAndCategory_IdAndTitleContainingIgnoreCase(
                CourseStatus.PUBLISHED, categoryId, title, page);
        return matches.map(CourseResponse::from);
    }

    // "My courses": a trainer gets their own, an admin gets all, drafts and archived included.
    @Transactional(readOnly = true)
    public Page<CourseResponse> manageable(CourseActor actor, Pageable page) {
        Page<Course> matches = actor.admin() ? courses.findAll(page) : courses.findByTrainerId(actor.id(), page);
        return matches.map(CourseResponse::from);
    }

    public CourseResponse updateCourse(CourseActor actor, UUID id, UpdateCourseRequest request) {
        Course course = ownedCourse(actor, id);
        // Detect an already stale form. JPA also checks for concurrent writes at flush time.
        if (!course.getVersion().equals(request.version())) {
            throw new OptimisticLockingFailureException("Stale course version");
        }
        Category category = request.categoryId() == null ? null : findCategory(request.categoryId());
        course.edit(request.title(), request.description(), category, request.level());
        return CourseResponse.from(courses.saveAndFlush(course));
    }

    public void deleteCourse(CourseActor actor, UUID courseId) {
        ownedCourse(actor, courseId).delete(now());
    }

    private Course ownedCourse(CourseActor actor, UUID id) {
        Course course = findCourse(id);
        actor.requireOwner(course.getTrainerId());
        return course;
    }

    private Course findCourse(UUID courseId) {
        return courses.findById(courseId).orElseThrow(() -> new CourseNotFoundException(courseId));
    }

    private Category findCategory(UUID categoryId) {
        return categories.findById(categoryId).orElseThrow(() -> new CategoryNotFoundException(categoryId));
    }

    // UTC, cut to microseconds because the column is DATETIME(6).
    private LocalDateTime now() {
        return LocalDateTime.now(clock).truncatedTo(ChronoUnit.MICROS);
    }
}
