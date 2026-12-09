package com.revature.p2.team.lms.course.service;

import com.revature.p2.team.lms.common.exceptions.ConflictException;
import com.revature.p2.team.lms.common.exceptions.NotFoundException;
import com.revature.p2.team.lms.course.enums.CourseStatus;
import com.revature.p2.team.lms.course.model.Course;
import com.revature.p2.team.lms.course.repository.CourseRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CourseAccessServiceTest {
    @Mock CourseRepository repository;
    @InjectMocks CourseAccessService service;

    private Course course(long id, Long trainer, CourseStatus status) {
        Course course = new Course("Course " + id, "Description");
        ReflectionTestUtils.setField(course, "id", id);
        course.setTrainerId(trainer);
        course.setStatus(status);
        return course;
    }

    @Test void activePublishedCourseAllowsEnrollment() {
        when(repository.findById(1L)).thenReturn(Optional.of(course(1, 10L, CourseStatus.PUBLISHED)));
        assertDoesNotThrow(() -> service.requirePublishedCourse(1L));
    }

    @Test void draftAndArchivedCoursesRejectEnrollment() {
        when(repository.findById(1L)).thenReturn(Optional.of(course(1, 10L, CourseStatus.DRAFT)));
        when(repository.findById(2L)).thenReturn(Optional.of(course(2, 10L, CourseStatus.ARCHIVED)));
        assertEquals("COURSE_NOT_PUBLISHED", assertThrows(ConflictException.class,
                () -> service.requirePublishedCourse(1L)).getCode());
        assertThrows(ConflictException.class, () -> service.requirePublishedCourse(2L));
    }

    @Test void missingAndInactiveCoursesRejectEnrollmentAndManagement() {
        Course inactive = course(2, 10L, CourseStatus.PUBLISHED);
        inactive.deactivate();
        when(repository.findById(1L)).thenReturn(Optional.empty());
        when(repository.findById(2L)).thenReturn(Optional.of(inactive));
        assertThrows(NotFoundException.class, () -> service.requirePublishedCourse(1L));
        assertThrows(NotFoundException.class, () -> service.requireTrainerCourse(10L, 2L));
        assertThrows(NotFoundException.class, () -> service.requirePublishedCourse(null));
        assertThrows(NotFoundException.class, () -> service.requirePublishedCourse(0L));
    }

    @Test void onlyAssignedTrainerManagesActiveCourse() {
        when(repository.findById(1L)).thenReturn(Optional.of(course(1, 10L, CourseStatus.DRAFT)));
        assertDoesNotThrow(() -> service.requireTrainerCourse(10L, 1L));
        assertThrows(AccessDeniedException.class, () -> service.requireTrainerCourse(20L, 1L));
        assertThrows(AccessDeniedException.class, () -> service.requireTrainerCourse(null, 1L));
    }

    @Test void unassignedCourseCannotBeManagedByArbitraryTrainer() {
        when(repository.findById(1L)).thenReturn(Optional.of(course(1, null, CourseStatus.DRAFT)));
        assertThrows(AccessDeniedException.class, () -> service.requireTrainerCourse(10L, 1L));
    }

    @Test void discoveryUsesTrainerScopedQueryAndReturnsOrderedProjection() {
        when(repository.findByTrainerIdAndActiveTrue(10L)).thenReturn(List.of(
                course(2, 10L, CourseStatus.PUBLISHED), course(1, 10L, CourseStatus.DRAFT)));
        var results = service.getTrainerCourses(10L);
        assertEquals(List.of(1L, 2L), results.stream().map(c -> c.id()).toList());
        assertEquals("Course 1", results.getFirst().title());
        assertThrows(AccessDeniedException.class, () -> service.getTrainerCourses(null));
    }

    @Test void activeCourseGuardAllowsExistingActiveCourse() {
        when(repository.findById(1L)).thenReturn(Optional.of(course(1, 10L, CourseStatus.DRAFT)));
        assertDoesNotThrow(() -> service.requireActiveCourse(1L));
    }
}
