package com.syskan.lms.course.application;

import com.syskan.lms.course.domain.Category;
import com.syskan.lms.course.domain.Course;
import com.syskan.lms.course.infrastructure.CategoryRepository;
import com.syskan.lms.course.infrastructure.CourseRepository;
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
// Owner checks (NOT_COURSE_OWNER) come with the security step; REST endpoints come next.
@Service
@Transactional
public class CourseService {

    private final CourseRepository courses;
    private final CategoryRepository categories;
    private final Clock clock;

    // Spring passes these in (constructor injection), so tests get the same real beans.
    public CourseService(CourseRepository courses, CategoryRepository categories, Clock clock) {
        this.courses = courses;
        this.categories = categories;
        this.clock = clock;
    }

    public CourseResponse createCourse(CreateCourseRequest request) {
        Course course = new Course(request.title(), request.description());
        if (request.categoryId() != null) {
            course.setCategory(findCategory(request.categoryId()));
        }
        course.setTrainerId(request.trainerId());
        course.setLevel(request.level());
        // saveAndFlush sends the INSERT now, so the returned version is the saved one (0).
        return CourseResponse.from(courses.saveAndFlush(course));
    }

    // readOnly = a small speed-up: Hibernate doesn't check the objects for changes.
    @Transactional(readOnly = true)
    public CourseResponse getCourse(UUID courseId) {
        return CourseResponse.from(findCourse(courseId));
    }

    public CourseResponse publishCourse(UUID courseId) {
        Course course = findCourse(courseId);
        course.publish(now());
        // Flush so the UPDATE runs (and version goes up) before we build the response.
        return CourseResponse.from(courses.saveAndFlush(course));
    }

    public CourseResponse archiveCourse(UUID courseId) {
        Course course = findCourse(courseId);
        course.archive();
        return CourseResponse.from(courses.saveAndFlush(course));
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
