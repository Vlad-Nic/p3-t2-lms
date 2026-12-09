package com.revature.p2.team.lms.course.service;

import com.revature.p2.team.lms.common.exceptions.ApiException;
import com.revature.p2.team.lms.common.exceptions.ConflictException;
import com.revature.p2.team.lms.common.exceptions.NotFoundException;
import com.revature.p2.team.lms.common.security.CurrentUser;
import com.revature.p2.team.lms.course.enums.CourseStatus;
import com.revature.p2.team.lms.course.model.Category;
import com.revature.p2.team.lms.course.model.Course;
import com.revature.p2.team.lms.course.model.CourseObjective;
import com.revature.p2.team.lms.course.repository.CategoryRepository;
import com.revature.p2.team.lms.course.repository.CourseObjectiveRepository;
import com.revature.p2.team.lms.course.repository.CoursePrerequisiteRepository;
import com.revature.p2.team.lms.course.repository.CourseRepository;
import com.revature.p2.team.lms.identity.service.IdentityService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

// Unit tests for the Step 19 additions to CourseService: editing details,
// removing an objective and soft-deleting a course. (The Step 15 rules stay
// in CourseServiceTest.)
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CourseServiceEditingTest {

    @Mock private CourseRepository courseRepository;
    @Mock private CategoryRepository categoryRepository;
    @Mock private CourseObjectiveRepository objectiveRepository;
    @Mock private CoursePrerequisiteRepository prerequisiteRepository;
    @Mock private IdentityService identityService;
    @Mock private CurrentUser currentUser;
    @Mock private jakarta.persistence.EntityManager entityManager;
    @Mock private org.springframework.context.ApplicationEventPublisher eventPublisher;

    @InjectMocks private CourseService service;

    @BeforeEach
    void setUp() {
        when(courseRepository.save(any(Course.class))).thenAnswer(call -> call.getArgument(0));
        when(objectiveRepository.save(any(CourseObjective.class))).thenAnswer(call -> call.getArgument(0));
        when(currentUser.find()).thenReturn(Optional.empty());
    }

    private Course course(long id, CourseStatus status) {
        Course course = new Course("Old", "Old text");
        ReflectionTestUtils.setField(course, "id", id);
        course.setStatus(status);
        when(courseRepository.findActiveForUpdate(id)).thenReturn(Optional.of(course));
        return course;
    }

    private CourseObjective objective(Course course, long id, int position) {
        CourseObjective objective = new CourseObjective(course, position, "Objective " + id);
        ReflectionTestUtils.setField(objective, "id", id);
        return objective;
    }

    @Test
    void updateTrimsTextAndKeepsTheCategoryWhenNoneIsGiven() {
        Course course = course(1L, CourseStatus.PUBLISHED);
        Category java = new Category("Java", null);
        course.setCategory(java);

        Course updated = service.updateDetails(1L, "  New title ", " New text ", null);

        assertThat(updated.getTitle()).isEqualTo("New title");
        assertThat(updated.getDescription()).isEqualTo("New text");
        assertThat(updated.getCategory()).isSameAs(java);
    }

    @Test
    void updateCanMoveTheCourseToAnotherCategory() {
        course(1L, CourseStatus.DRAFT);
        Category cloud = new Category("Cloud", null);
        when(categoryRepository.findById(4L)).thenReturn(Optional.of(cloud));

        assertThat(service.updateDetails(1L, "T", "D", 4L).getCategory()).isSameAs(cloud);
    }

    @Test
    void updateRejectsABlankTitle() {
        course(1L, CourseStatus.DRAFT);

        assertThatThrownBy(() -> service.updateDetails(1L, " ", "D", null)).isInstanceOf(ApiException.class);
    }

    @Test
    void removingAnObjectiveRenumbersTheOthers() {
        Course course = course(1L, CourseStatus.DRAFT);
        CourseObjective first = objective(course, 10L, 1);
        CourseObjective second = objective(course, 11L, 2);
        CourseObjective third = objective(course, 12L, 3);
        when(objectiveRepository.findByCourse_IdAndActiveTrueOrderByPositionAsc(1L))
                .thenReturn(List.of(first, second, third));

        service.removeObjective(1L, 11L);

        assertThat(second.isActive()).isFalse();
        assertThat(first.getPosition()).isEqualTo(1);
        assertThat(third.getPosition()).isEqualTo(2);
    }

    @Test
    void aPublishedCourseKeepsItsLastObjective() {
        Course course = course(1L, CourseStatus.PUBLISHED);
        when(objectiveRepository.findByCourse_IdAndActiveTrueOrderByPositionAsc(1L))
                .thenReturn(List.of(objective(course, 10L, 1)));

        assertThatThrownBy(() -> service.removeObjective(1L, 10L))
                .isInstanceOfSatisfying(ConflictException.class,
                        error -> assertThat(error.getCode()).isEqualTo("LAST_OBJECTIVE"));
    }

    @Test
    void aDraftMayRemoveItsLastObjective() {
        Course course = course(1L, CourseStatus.DRAFT);
        CourseObjective only = objective(course, 10L, 1);
        when(objectiveRepository.findByCourse_IdAndActiveTrueOrderByPositionAsc(1L)).thenReturn(List.of(only));

        service.removeObjective(1L, 10L);

        assertThat(only.isActive()).isFalse();
    }

    @Test
    void removingAnUnknownObjectiveIsNotFound() {
        course(1L, CourseStatus.DRAFT);
        when(objectiveRepository.findByCourse_IdAndActiveTrueOrderByPositionAsc(1L)).thenReturn(List.of());

        assertThatThrownBy(() -> service.removeObjective(1L, 99L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void draftsAndArchivedCoursesCanBeDeletedButPublishedOnesCannot() {
        Course draft = course(1L, CourseStatus.DRAFT);
        Course archived = course(2L, CourseStatus.ARCHIVED);
        course(3L, CourseStatus.PUBLISHED);

        service.softDelete(1L);
        service.softDelete(2L);

        assertThat(draft.isActive()).isFalse();
        assertThat(archived.isActive()).isFalse();
        assertThatThrownBy(() -> service.softDelete(3L))
                .isInstanceOfSatisfying(ConflictException.class,
                        error -> assertThat(error.getCode()).isEqualTo("COURSE_PUBLISHED"));
    }
}
