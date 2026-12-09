package com.revature.p2.team.lms.course.service;

import com.revature.p2.team.lms.common.exceptions.ApiException;
import com.revature.p2.team.lms.common.exceptions.NotFoundException;
import com.revature.p2.team.lms.common.security.AuthenticatedUser;
import com.revature.p2.team.lms.common.security.CurrentUser;
import com.revature.p2.team.lms.common.security.RoleName;
import com.revature.p2.team.lms.course.dto.CourseResponse;
import com.revature.p2.team.lms.course.dto.CourseSummaryResponse;
import com.revature.p2.team.lms.course.dto.PageResponse;
import com.revature.p2.team.lms.course.enums.CourseStatus;
import com.revature.p2.team.lms.course.model.Category;
import com.revature.p2.team.lms.course.model.Course;
import com.revature.p2.team.lms.course.model.CourseObjective;
import com.revature.p2.team.lms.course.model.CoursePrerequisite;
import com.revature.p2.team.lms.course.repository.CategoryRepository;
import com.revature.p2.team.lms.course.repository.CourseObjectiveRepository;
import com.revature.p2.team.lms.course.repository.CoursePrerequisiteRepository;
import com.revature.p2.team.lms.course.repository.CourseRepository;
import com.revature.p2.team.lms.identity.dto.UserSummary;
import com.revature.p2.team.lms.identity.service.IdentityService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Unit tests for the Step 17 read side: mapping to DTOs, visibility and paging.
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CourseQueryServiceTest {

    @Mock private CourseRepository courseRepository;
    @Mock private CategoryRepository categoryRepository;
    @Mock private CourseObjectiveRepository objectiveRepository;
    @Mock private CoursePrerequisiteRepository prerequisiteRepository;
    @Mock private IdentityService identityService;
    @Mock private CurrentUser currentUser;

    @InjectMocks private CourseQueryService service;

    @BeforeEach
    void setUp() {
        when(currentUser.find()).thenReturn(Optional.empty());
        when(objectiveRepository.findByCourse_IdAndActiveTrueOrderByPositionAsc(any())).thenReturn(List.of());
        when(prerequisiteRepository.findByCourse_IdAndActiveTrue(any())).thenReturn(List.of());
        when(identityService.findUserById(7L)).thenReturn(Optional.of(
                new UserSummary(7L, "t@lms.dev", "Tina", "Turner", Set.of(RoleName.TRAINER), true)));
    }

    private Course course(long id, CourseStatus status) {
        Course course = new Course("Course " + id, "About " + id);
        ReflectionTestUtils.setField(course, "id", id);
        course.setStatus(status);
        when(courseRepository.findById(id)).thenReturn(Optional.of(course));
        return course;
    }

    private Category category(long id, String name) {
        Category category = new Category(name, null);
        ReflectionTestUtils.setField(category, "id", id);
        return category;
    }

    private void loggedIn(long id, RoleName role) {
        when(currentUser.find()).thenReturn(Optional.of(new AuthenticatedUser(id, "u@lms.dev", Set.of(role))));
    }

    @Test
    void catalogueAsksForPublishedCoursesAndMapsThemToSummaries() {
        Course java = course(1L, CourseStatus.PUBLISHED);
        java.setCategory(category(3L, "Java"));
        java.setTrainerId(7L);
        when(courseRepository.searchCatalogue(eq(CourseStatus.PUBLISHED), eq(3L), eq("%java%"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(java), PageRequest.of(0, 20), 1));

        PageResponse<CourseSummaryResponse> page = service.searchCatalogue("  Java ", 3L, 0, 20);

        assertThat(page.totalElements()).isEqualTo(1);
        CourseSummaryResponse item = page.items().get(0);
        assertThat(item.title()).isEqualTo("Course 1");
        assertThat(item.category().name()).isEqualTo("Java");
        assertThat(item.trainer().displayName()).isEqualTo("Tina Turner");
        assertThat(item.status()).isEqualTo(CourseStatus.PUBLISHED);
    }

    @Test
    void catalogueSortsByTitleAndTreatsABlankQueryAsNoFilter() {
        when(courseRepository.searchCatalogue(any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(2, 5), 0));
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);

        PageResponse<CourseSummaryResponse> page = service.searchCatalogue("   ", null, 2, 5);

        verify(courseRepository).searchCatalogue(eq(CourseStatus.PUBLISHED), eq(null), eq(null), pageable.capture());
        assertThat(pageable.getValue().getSort().getOrderFor("title")).isNotNull();
        assertThat(page.items()).isEmpty();
        assertThat(page.page()).isEqualTo(2);
    }

    @Test
    void likePatternEscapesWildcardsTypedByTheUser() {
        assertThat(CourseQueryService.likePattern("100%_Java!")).isEqualTo("%100!%!_java!!%");
        assertThat(CourseQueryService.likePattern(null)).isNull();
    }

    @Test
    void rejectsBadPagingAndTooLongQueries() {
        String tooLong = "a".repeat(CourseQueryService.MAX_QUERY_LENGTH + 1);

        assertThatThrownBy(() -> service.searchCatalogue(null, null, -1, 20))
                .isInstanceOf(ApiException.class).hasMessageContaining("page");
        assertThatThrownBy(() -> service.searchCatalogue(null, null, 0, 0)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> service.listCategories(0, 101)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> service.searchCatalogue(tooLong, null, 0, 20))
                .isInstanceOfSatisfying(ApiException.class,
                        error -> assertThat(error.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void listCategoriesReturnsIdAndNameOnly() {
        when(categoryRepository.findByActiveTrue(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(category(1L, "Cloud"), category(2L, "Java")), PageRequest.of(0, 20), 2));

        assertThat(service.listCategories(0, 20).items())
                .extracting(c -> c.name()).containsExactly("Cloud", "Java");
    }

    @Test
    void detailsIncludeOrderedObjectivesActivePrerequisitesAndUtcTimes() {
        Course spring = course(2L, CourseStatus.PUBLISHED);
        Course basics = course(1L, CourseStatus.PUBLISHED);
        Course deleted = course(9L, CourseStatus.PUBLISHED);
        deleted.deactivate();
        ReflectionTestUtils.setField(spring, "createdAt", LocalDateTime.of(2026, 12, 5, 10, 0));
        CourseObjective first = new CourseObjective(spring, 1, "Build an API");
        when(objectiveRepository.findByCourse_IdAndActiveTrueOrderByPositionAsc(2L)).thenReturn(List.of(first));
        when(prerequisiteRepository.findByCourse_IdAndActiveTrue(2L)).thenReturn(List.of(
                new CoursePrerequisite(spring, basics), new CoursePrerequisite(spring, deleted)));

        CourseResponse response = service.getCourseDetails(2L);

        assertThat(response.objectives()).extracting(o -> o.text()).containsExactly("Build an API");
        assertThat(response.prerequisites()).extracting(p -> p.id()).containsExactly(1L);
        assertThat(response.createdAt()).hasToString("2026-12-05T10:00:00Z");
        assertThat(response.modifiedAt()).isNull();
        assertThat(response.category()).isNull();
        assertThat(response.trainer()).isNull();
    }

    @Test
    void aDeactivatedCategoryAndAnUnknownTrainerAreShownAsEmpty() {
        Course course = course(1L, CourseStatus.PUBLISHED);
        Category old = category(3L, "Old");
        old.deactivate();
        course.setCategory(old);
        course.setTrainerId(99L);
        when(identityService.findUserById(99L)).thenReturn(Optional.empty());

        CourseResponse response = service.getCourseDetails(1L);

        assertThat(response.category()).isNull();
        assertThat(response.trainer()).isNull();
    }

    @Test
    void draftsAreHiddenFromLearnersAndAnonymousCallers() {
        course(1L, CourseStatus.DRAFT).setTrainerId(7L);

        assertThatThrownBy(() -> service.getCourseDetails(1L)).isInstanceOf(NotFoundException.class);
        loggedIn(8L, RoleName.LEARNER);
        assertThatThrownBy(() -> service.getCourseDetails(1L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void draftsAreVisibleToTheirTrainerAndToAdmins() {
        course(1L, CourseStatus.DRAFT).setTrainerId(7L);

        loggedIn(7L, RoleName.TRAINER);
        assertThat(service.getCourseDetails(1L).status()).isEqualTo(CourseStatus.DRAFT);
        loggedIn(1L, RoleName.ADMIN);
        assertThat(service.getCourseDetails(1L).id()).isEqualTo(1L);
    }

    @Test
    void anotherTrainerCannotSeeADraftWithoutATrainer() {
        course(1L, CourseStatus.ARCHIVED);
        loggedIn(7L, RoleName.TRAINER);

        assertThatThrownBy(() -> service.getCourseDetails(1L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void missingAndSoftDeletedCoursesAreNotFound() {
        when(courseRepository.findById(5L)).thenReturn(Optional.empty());
        course(6L, CourseStatus.PUBLISHED).deactivate();

        assertThatThrownBy(() -> service.getCourseDetails(5L)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.getCourseDetails(6L)).isInstanceOf(NotFoundException.class);
    }
}
