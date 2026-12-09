package com.revature.p2.team.lms.course.service;

import com.revature.p2.team.lms.common.exceptions.ApiException;
import com.revature.p2.team.lms.common.exceptions.NotFoundException;
import com.revature.p2.team.lms.common.security.AuthenticatedUser;
import com.revature.p2.team.lms.common.security.CurrentUser;
import com.revature.p2.team.lms.common.security.RoleName;
import com.revature.p2.team.lms.course.enums.CourseStatus;
import com.revature.p2.team.lms.course.model.Category;
import com.revature.p2.team.lms.course.model.Course;
import com.revature.p2.team.lms.course.model.CourseObjective;
import com.revature.p2.team.lms.course.model.CoursePrerequisite;
import com.revature.p2.team.lms.course.repository.CategoryRepository;
import com.revature.p2.team.lms.course.repository.CourseObjectiveRepository;
import com.revature.p2.team.lms.course.repository.CoursePrerequisiteRepository;
import com.revature.p2.team.lms.course.repository.CourseRepository;
import com.revature.p2.team.lms.identity.service.IdentityService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Unit tests for the Step 15 course rules. No database: the repositories,
// identity module and logged-in user are Mockito mocks, so each test controls
// exactly what the service "sees".
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CourseServiceTest {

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
        // save(...) returns the same object it was given, like the real repository.
        when(courseRepository.save(any(Course.class))).thenAnswer(call -> call.getArgument(0));
        when(objectiveRepository.save(any(CourseObjective.class))).thenAnswer(call -> call.getArgument(0));
        when(prerequisiteRepository.save(any(CoursePrerequisite.class))).thenAnswer(call -> call.getArgument(0));
        when(currentUser.find()).thenReturn(Optional.of(
                new AuthenticatedUser(5L, "trainer@lms.dev", Set.of(RoleName.TRAINER))));
        when(prerequisiteRepository.findByCourse_IdAndPrerequisiteCourse_Id(any(), any())).thenReturn(Optional.empty());
        when(prerequisiteRepository.findByCourse_IdAndActiveTrue(any())).thenReturn(List.of());
    }

    // ---------- test helpers ----------

    // A saved course: gives it an id (normally set by the database) and makes
    // findById return it.
    private Course savedCourse(long id) {
        Course course = new Course("Course " + id, "About course " + id);
        ReflectionTestUtils.setField(course, "id", id);
        when(courseRepository.findById(id)).thenReturn(Optional.of(course));
        when(courseRepository.findActiveForUpdate(id)).thenReturn(Optional.of(course));
        return course;
    }

    private Category activeCategory(long id) {
        Category category = new Category("Category " + id, null);
        ReflectionTestUtils.setField(category, "id", id);
        return category;
    }

    private void givenObjectives(long courseId, int count) {
        Course course = new Course("x", "y");
        List<CourseObjective> objectives = new java.util.ArrayList<>();
        for (int i = 1; i <= count; i++) {
            objectives.add(new CourseObjective(course, i, "Objective " + i));
        }
        when(objectiveRepository.findByCourse_IdAndActiveTrueOrderByPositionAsc(courseId)).thenReturn(objectives);
    }

    // "from requires to" as an active link, returned when the walk visits "from".
    private void givenActiveLinks(Course from, Course... to) {
        List<CoursePrerequisite> links = new java.util.ArrayList<>();
        for (Course target : to) {
            links.add(new CoursePrerequisite(from, target));
        }
        when(prerequisiteRepository.findByCourse_IdAndActiveTrue(from.getId())).thenReturn(links);
    }

    private static void assertApiError(Throwable thrown, HttpStatus status, String code) {
        assertThat(thrown).isInstanceOf(ApiException.class);
        ApiException error = (ApiException) thrown;
        assertThat(error.getStatus()).isEqualTo(status);
        assertThat(error.getCode()).isEqualTo(code);
    }

    // ---------- tests ----------

    @Nested
    class CreatingAndReading {

        @Test
        void createDraftTrimsTextStartsAsDraftAndRecordsTheUser() {
            Course course = service.createDraft("  Java Basics  ", "  Intro  ");

            assertThat(course.getTitle()).isEqualTo("Java Basics");
            assertThat(course.getDescription()).isEqualTo("Intro");
            assertThat(course.getStatus()).isEqualTo(CourseStatus.DRAFT);
            assertThat(course.getCreatedBy()).isEqualTo("trainer@lms.dev");
            verify(courseRepository).save(course);
        }

        @Test
        void createDraftUsesSystemWhenNobodyIsLoggedIn() {
            when(currentUser.find()).thenReturn(Optional.empty());

            Course course = service.createDraft("Java", "Intro");

            assertThat(course.getCreatedBy()).isEqualTo("system");
        }

        @Test
        void createDraftRejectsBlankOrMissingText() {
            assertApiError(catchError(() -> service.createDraft("   ", "Intro")), HttpStatus.BAD_REQUEST, "INVALID_COURSE");
            assertApiError(catchError(() -> service.createDraft(null, "Intro")), HttpStatus.BAD_REQUEST, "INVALID_COURSE");
            assertApiError(catchError(() -> service.createDraft("Java", "")), HttpStatus.BAD_REQUEST, "INVALID_COURSE");
            verify(courseRepository, never()).save(any());
        }

        @Test
        void createDraftRejectsATitleLongerThan200Characters() {
            String longTitle = "a".repeat(CourseService.MAX_TITLE_LENGTH + 1);

            assertApiError(catchError(() -> service.createDraft(longTitle, "Intro")), HttpStatus.BAD_REQUEST, "INVALID_COURSE");
        }

        @Test
        void getCourseReturnsAnActiveCourse() {
            Course course = savedCourse(1L);

            assertThat(service.getCourse(1L)).isSameAs(course);
        }

        @Test
        void getCourseTreatsMissingAndDeactivatedCoursesAsNotFound() {
            when(courseRepository.findById(9L)).thenReturn(Optional.empty());
            savedCourse(2L).deactivate();

            assertThatThrownBy(() -> service.getCourse(9L)).isInstanceOf(NotFoundException.class);
            assertThatThrownBy(() -> service.getCourse(2L)).isInstanceOf(NotFoundException.class);
        }

        @Test
        void countActiveCoursesAsksTheRepository() {
            when(courseRepository.countByActiveTrue()).thenReturn(4L);

            assertThat(service.countActiveCourses()).isEqualTo(4L);
        }
    }

    @Nested
    class CategoryTrainerAndObjectives {

        @Test
        void assignCategorySetsAnActiveCategory() {
            Course course = savedCourse(1L);
            Category category = activeCategory(3L);
            when(categoryRepository.findById(3L)).thenReturn(Optional.of(category));

            assertThat(service.assignCategory(1L, 3L).getCategory()).isSameAs(category);
            assertThat(course.getModifiedBy()).isEqualTo("trainer@lms.dev");
        }

        @Test
        void assignCategoryRejectsMissingOrDeactivatedCategories() {
            savedCourse(1L);
            Category inactive = activeCategory(4L);
            inactive.deactivate();
            when(categoryRepository.findById(3L)).thenReturn(Optional.empty());
            when(categoryRepository.findById(4L)).thenReturn(Optional.of(inactive));

            assertThatThrownBy(() -> service.assignCategory(1L, 3L)).isInstanceOf(NotFoundException.class);
            assertThatThrownBy(() -> service.assignCategory(1L, 4L)).isInstanceOf(NotFoundException.class);
        }

        @Test
        void assignTrainerAcceptsOnlyAnActiveUserWithTheTrainerRole() {
            savedCourse(1L);
            when(identityService.isActiveUserWithRole(7L, RoleName.TRAINER)).thenReturn(true);
            when(identityService.isActiveUserWithRole(8L, RoleName.TRAINER)).thenReturn(false);

            assertThat(service.assignTrainer(1L, 7L).getTrainerId()).isEqualTo(7L);
            assertApiError(catchError(() -> service.assignTrainer(1L, 8L)), HttpStatus.BAD_REQUEST, "NOT_A_TRAINER");
            assertApiError(catchError(() -> service.assignTrainer(1L, null)), HttpStatus.BAD_REQUEST, "NOT_A_TRAINER");
        }

        @Test
        void addObjectiveGoesAtTheEndOfTheList() {
            savedCourse(1L);
            givenObjectives(1L, 2);

            CourseObjective objective = service.addObjective(1L, "  Write a loop  ");

            assertThat(objective.getPosition()).isEqualTo(3);
            assertThat(objective.getText()).isEqualTo("Write a loop");
        }

        @Test
        void addObjectiveRejectsBlankOrTooLongText() {
            savedCourse(1L);
            String tooLong = "a".repeat(CourseService.MAX_OBJECTIVE_LENGTH + 1);

            assertApiError(catchError(() -> service.addObjective(1L, " ")), HttpStatus.BAD_REQUEST, "INVALID_COURSE");
            assertApiError(catchError(() -> service.addObjective(1L, tooLong)), HttpStatus.BAD_REQUEST, "INVALID_COURSE");
        }
    }

    @Nested
    class PublishingAndArchiving {

        @Test
        void publishSucceedsWhenCategoryTrainerAndObjectivesArePresent() {
            Course course = savedCourse(1L);
            course.setCategory(activeCategory(3L));
            course.setTrainerId(7L);
            givenObjectives(1L, 1);

            assertThat(service.publish(1L).getStatus()).isEqualTo(CourseStatus.PUBLISHED);
        }

        @Test
        void publishListsEverythingThatIsMissing() {
            savedCourse(1L);
            givenObjectives(1L, 0);

            Throwable thrown = catchError(() -> service.publish(1L));

            assertApiError(thrown, HttpStatus.CONFLICT, "COURSE_NOT_READY");
            assertThat(thrown).hasMessageContaining("an active category")
                    .hasMessageContaining("a trainer")
                    .hasMessageContaining("at least one objective");
        }

        @Test
        void publishRejectsADeactivatedCategory() {
            Course course = savedCourse(1L);
            Category category = activeCategory(3L);
            category.deactivate();
            course.setCategory(category);
            course.setTrainerId(7L);
            givenObjectives(1L, 1);

            Throwable thrown = catchError(() -> service.publish(1L));

            assertApiError(thrown, HttpStatus.CONFLICT, "COURSE_NOT_READY");
            assertThat(thrown).hasMessageContaining("an active category").hasMessageNotContaining("a trainer");
        }

        @Test
        void publishWorksOnlyFromDraft() {
            savedCourse(1L).setStatus(CourseStatus.PUBLISHED);

            assertApiError(catchError(() -> service.publish(1L)), HttpStatus.CONFLICT, "INVALID_STATUS");
        }

        @Test
        void archiveWorksOnlyFromPublished() {
            savedCourse(1L).setStatus(CourseStatus.PUBLISHED);
            savedCourse(2L);

            assertThat(service.archive(1L).getStatus()).isEqualTo(CourseStatus.ARCHIVED);
            assertApiError(catchError(() -> service.archive(2L)), HttpStatus.CONFLICT, "INVALID_STATUS");
        }
    }

    @Nested
    class Prerequisites {

        @Test
        void addPrerequisiteSavesANewLink() {
            Course a = savedCourse(1L);
            Course b = savedCourse(2L);

            CoursePrerequisite link = service.addPrerequisite(1L, 2L);

            assertThat(link.getCourse()).isSameAs(a);
            assertThat(link.getPrerequisiteCourse()).isSameAs(b);
            assertThat(link.isActive()).isTrue();
        }

        @Test
        void aCourseCannotRequireItself() {
            assertApiError(catchError(() -> service.addPrerequisite(1L, 1L)), HttpStatus.BAD_REQUEST, "INVALID_COURSE");
        }

        @Test
        void anActiveDuplicateLinkIsRejected() {
            Course a = savedCourse(1L);
            Course b = savedCourse(2L);
            when(prerequisiteRepository.findByCourse_IdAndPrerequisiteCourse_Id(1L, 2L))
                    .thenReturn(Optional.of(new CoursePrerequisite(a, b)));

            assertApiError(catchError(() -> service.addPrerequisite(1L, 2L)), HttpStatus.CONFLICT, "PREREQUISITE_EXISTS");
        }

        @Test
        void aRemovedLinkIsReactivatedInsteadOfInsertedAgain() {
            Course a = savedCourse(1L);
            Course b = savedCourse(2L);
            CoursePrerequisite old = new CoursePrerequisite(a, b);
            old.deactivate();
            when(prerequisiteRepository.findByCourse_IdAndPrerequisiteCourse_Id(1L, 2L)).thenReturn(Optional.of(old));

            CoursePrerequisite link = service.addPrerequisite(1L, 2L);

            assertThat(link).isSameAs(old);
            assertThat(link.isActive()).isTrue();
        }

        @Test
        void aDirectLoopIsRejected() {
            // B already requires A. Making A require B would close the loop A -> B -> A.
            Course a = savedCourse(1L);
            Course b = savedCourse(2L);
            givenActiveLinks(b, a);

            assertApiError(catchError(() -> service.addPrerequisite(1L, 2L)), HttpStatus.CONFLICT, "PREREQUISITE_CYCLE");
            verify(prerequisiteRepository, never()).save(any());
        }

        @Test
        void aLongerLoopIsRejected() {
            // C requires B, B requires A. Making A require C would close A -> C -> B -> A.
            Course a = savedCourse(1L);
            Course b = savedCourse(2L);
            Course c = savedCourse(3L);
            givenActiveLinks(c, b);
            givenActiveLinks(b, a);

            assertApiError(catchError(() -> service.addPrerequisite(1L, 3L)), HttpStatus.CONFLICT, "PREREQUISITE_CYCLE");
        }

        @Test
        void sharedPrerequisitesThatAreNotALoopAreAllowed() {
            // B and C both require D, and C also requires B (a diamond, not a loop).
            // Making A require C is fine; D is reached twice but visited once.
            savedCourse(1L);
            Course b = savedCourse(2L);
            Course c = savedCourse(3L);
            Course d = savedCourse(4L);
            givenActiveLinks(c, b, d);
            givenActiveLinks(b, d);

            assertThat(service.addPrerequisite(1L, 3L).isActive()).isTrue();
        }

        @Test
        void removePrerequisiteDeactivatesTheLink() {
            Course a = savedCourse(1L);
            Course b = savedCourse(2L);
            CoursePrerequisite link = new CoursePrerequisite(a, b);
            when(prerequisiteRepository.findByCourse_IdAndPrerequisiteCourse_Id(1L, 2L)).thenReturn(Optional.of(link));

            service.removePrerequisite(1L, 2L);

            assertThat(link.isActive()).isFalse();
            verify(prerequisiteRepository).save(link);
        }

        @Test
        void removingALinkThatIsNotActiveIsNotFound() {
            Course a = savedCourse(1L);
            Course b = savedCourse(2L);
            CoursePrerequisite removed = new CoursePrerequisite(a, b);
            removed.deactivate();
            when(prerequisiteRepository.findByCourse_IdAndPrerequisiteCourse_Id(1L, 2L)).thenReturn(Optional.of(removed));

            assertThatThrownBy(() -> service.removePrerequisite(1L, 2L)).isInstanceOf(NotFoundException.class);
            assertThatThrownBy(() -> service.removePrerequisite(1L, 3L)).isInstanceOf(NotFoundException.class);
        }
    }

    // Runs the code and returns what it threw (fails the test if nothing was thrown).
    private static Throwable catchError(Runnable code) {
        try {
            code.run();
        } catch (RuntimeException e) {
            return e;
        }
        throw new AssertionError("Expected an exception, but none was thrown");
    }
}
