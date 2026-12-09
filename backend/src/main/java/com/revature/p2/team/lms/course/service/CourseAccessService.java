package com.revature.p2.team.lms.course.service;

import com.revature.p2.team.lms.common.exceptions.ConflictException;
import com.revature.p2.team.lms.common.exceptions.NotFoundException;
import com.revature.p2.team.lms.course.dto.CourseReference;
import com.revature.p2.team.lms.course.enums.CourseStatus;
import com.revature.p2.team.lms.course.model.Course;
import com.revature.p2.team.lms.course.repository.CourseRepository;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read-only M2 contract. Callers must authenticate and authorize the actor's role. */
@Service
@Transactional(readOnly = true)
public class CourseAccessService {
    private final CourseRepository repository;

    public CourseAccessService(CourseRepository repository) {
        this.repository = repository;
    }

    public void requireActiveCourse(Long courseId) {
        findActive(courseId);
    }

    public void requirePublishedCourse(Long courseId) {
        if (findActive(courseId).getStatus() != CourseStatus.PUBLISHED) {
            throw new ConflictException("COURSE_NOT_PUBLISHED", "Only published courses can be enrolled in.");
        }
    }

    public void requireTrainerCourse(Long trainerId, Long courseId) {
        if (!isAssignedTrainer(trainerId, courseId)) {
            throw new AccessDeniedException("You do not manage this course.");
        }
    }

    public boolean isAssignedTrainer(Long trainerId, Long courseId) {
        Course course = findActive(courseId);
        return trainerId != null && Objects.equals(trainerId, course.getTrainerId());
    }

    public List<CourseReference> getTrainerCourses(Long trainerId) {
        if (trainerId == null) throw new AccessDeniedException("Authenticated trainer is required.");
        return repository.findByTrainerIdAndActiveTrue(trainerId).stream()
                .sorted(Comparator.comparing(Course::getId))
                .map(course -> new CourseReference(course.getId(), course.getTitle(), course.getDescription(), course.getStatus()))
                .toList();
    }

    private Course findActive(Long courseId) {
        if (courseId == null || courseId <= 0) throw new NotFoundException("Course not found.");
        return repository.findById(courseId).filter(Course::isActive)
                .orElseThrow(() -> new NotFoundException("Course not found."));
    }
}
