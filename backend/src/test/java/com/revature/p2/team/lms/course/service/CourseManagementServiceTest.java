package com.revature.p2.team.lms.course.service;

import com.revature.p2.team.lms.common.exceptions.ApiException;
import com.revature.p2.team.lms.common.security.AuthenticatedUser;
import com.revature.p2.team.lms.common.security.CurrentUser;
import com.revature.p2.team.lms.common.security.RoleName;
import com.revature.p2.team.lms.course.dto.CreateCourseRequest;
import com.revature.p2.team.lms.course.model.Course;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Unit tests for the Step 19 "who may change this course" checks.
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CourseManagementServiceTest {

    @Mock private CourseService courseService;
    @Mock private CourseQueryService queryService;
    @Mock private CurrentUser currentUser;

    @InjectMocks private CourseManagementService service;

    @BeforeEach
    void setUp() {
        Course created = new Course("T", "D");
        ReflectionTestUtils.setField(created, "id", 1L);
        when(courseService.createDraft(any(), any())).thenReturn(created);
    }

    private void loggedIn(long id, RoleName role) {
        AuthenticatedUser user = new AuthenticatedUser(id, "u@lms.dev", Set.of(role));
        when(currentUser.require()).thenReturn(user);
        when(currentUser.find()).thenReturn(Optional.of(user));
    }

    private void courseWithTrainer(long courseId, Long trainerId) {
        Course course = new Course("T", "D");
        course.setTrainerId(trainerId);
        when(courseService.getCourseForUpdate(courseId)).thenReturn(course);
    }

    @Test
    void aTrainerBecomesTheTrainerOfTheirNewCourse() {
        loggedIn(7L, RoleName.TRAINER);

        service.create(new CreateCourseRequest("T", "D", 3L, null, List.of("One", "Two")));

        verify(courseService).assignTrainer(1L, 7L);
        verify(courseService).assignCategory(1L, 3L);
        verify(courseService).addObjective(1L, "One");
        verify(courseService).addObjective(1L, "Two");
        verify(queryService).getCourseDetails(1L);
    }

    @Test
    void aTrainerMayNameThemselvesAsTrainer() {
        loggedIn(7L, RoleName.TRAINER);

        service.create(new CreateCourseRequest("T", "D", null, 7L, null));

        verify(courseService).assignTrainer(1L, 7L);
        verify(courseService, never()).assignCategory(anyLong(), anyLong());
    }

    @Test
    void anAdminWithoutATrainerLeavesItEmpty() {
        loggedIn(1L, RoleName.ADMIN);

        service.create(new CreateCourseRequest("T", "D", null, null, null));

        verify(courseService, never()).assignTrainer(anyLong(), anyLong());
    }

    @Test
    void aTrainerCannotChangeACourseWithoutATrainerOrSomeoneElsesCourse() {
        loggedIn(7L, RoleName.TRAINER);
        courseWithTrainer(2L, null);
        courseWithTrainer(3L, 8L);

        for (long courseId : new long[] {2L, 3L}) {
            assertThatThrownBy(() -> service.publish(courseId))
                    .isInstanceOfSatisfying(ApiException.class,
                            error -> assertThat(error.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        }
        verify(courseService, never()).publish(anyLong());
    }

    @Test
    void theOwnerAndAnAdminCanChangeTheCourse() {
        courseWithTrainer(2L, 7L);

        loggedIn(7L, RoleName.TRAINER);
        service.archive(2L);
        service.removeObjective(2L, 10L);
        service.removePrerequisite(2L, 5L);
        loggedIn(1L, RoleName.ADMIN);
        service.softDelete(2L);

        verify(courseService).archive(2L);
        verify(courseService).removeObjective(2L, 10L);
        verify(courseService).removePrerequisite(2L, 5L);
        verify(courseService).softDelete(2L);
    }
}
