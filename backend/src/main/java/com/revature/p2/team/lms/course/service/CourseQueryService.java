package com.revature.p2.team.lms.course.service;

import com.revature.p2.team.lms.common.exceptions.ApiException;
import com.revature.p2.team.lms.common.exceptions.NotFoundException;
import com.revature.p2.team.lms.common.security.AuthenticatedUser;
import com.revature.p2.team.lms.common.security.CurrentUser;
import com.revature.p2.team.lms.course.dto.CategoryResponse;
import com.revature.p2.team.lms.course.dto.CourseObjectiveResponse;
import com.revature.p2.team.lms.course.dto.CoursePrerequisiteResponse;
import com.revature.p2.team.lms.course.dto.CourseResponse;
import com.revature.p2.team.lms.course.dto.CourseSummaryResponse;
import com.revature.p2.team.lms.course.dto.PageResponse;
import com.revature.p2.team.lms.course.dto.TrainerSummaryResponse;
import com.revature.p2.team.lms.course.enums.CourseStatus;
import com.revature.p2.team.lms.course.model.Category;
import com.revature.p2.team.lms.course.model.Course;
import com.revature.p2.team.lms.course.repository.CategoryRepository;
import com.revature.p2.team.lms.course.repository.CourseObjectiveRepository;
import com.revature.p2.team.lms.course.repository.CoursePrerequisiteRepository;
import com.revature.p2.team.lms.course.repository.CourseRepository;
import com.revature.p2.team.lms.identity.service.IdentityService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

// Read side of Module 2 (Step 17): turns course rows into the response DTOs the
// frontend already expects (CourseCard, CourseDetails, category filter).
// Entities never leave this class; controllers only see DTOs.
//
// Visibility rules:
//  - The catalogue lists only active PUBLISHED courses.
//  - A course's details are visible to everyone when PUBLISHED. A DRAFT or
//    ARCHIVED course is visible only to an ADMIN or the course's own trainer.
//    Anyone else gets 404, so hidden courses don't reveal that they exist.
@Service
@Transactional(readOnly = true)
public class CourseQueryService {

    static final int MAX_PAGE_SIZE = 100;
    static final int MAX_QUERY_LENGTH = 200;

    private final CourseRepository courseRepository;
    private final CategoryRepository categoryRepository;
    private final CourseObjectiveRepository objectiveRepository;
    private final CoursePrerequisiteRepository prerequisiteRepository;
    private final IdentityService identityService;
    private final CurrentUser currentUser;

    public CourseQueryService(CourseRepository courseRepository,
                              CategoryRepository categoryRepository,
                              CourseObjectiveRepository objectiveRepository,
                              CoursePrerequisiteRepository prerequisiteRepository,
                              IdentityService identityService,
                              CurrentUser currentUser) {
        this.courseRepository = courseRepository;
        this.categoryRepository = categoryRepository;
        this.objectiveRepository = objectiveRepository;
        this.prerequisiteRepository = prerequisiteRepository;
        this.identityService = identityService;
        this.currentUser = currentUser;
    }

    // GET /api/v1/courses: one page of published courses, A-Z by title.
    // query matches title or description (case-insensitive); categoryId is optional.
    public PageResponse<CourseSummaryResponse> searchCatalogue(String query, Long categoryId, int page, int size) {
        PageRequest pageRequest = pageRequest(page, size, Sort.by("title").ascending().and(Sort.by("id")));
        Page<Course> result = courseRepository.searchCatalogue(
                CourseStatus.PUBLISHED, categoryId, likePattern(query), pageRequest);
        return toPage(result, this::toSummary);
    }

    // GET /api/v1/courses/manage (Step 19): the courses this user may manage,
    // in every status (DRAFT, PUBLISHED, ARCHIVED), A-Z. An admin sees all
    // active courses; a trainer only their own.
    public PageResponse<CourseSummaryResponse> listManageable(int page, int size) {
        PageRequest pageRequest = pageRequest(page, size, Sort.by("title").ascending().and(Sort.by("id")));
        AuthenticatedUser user = currentUser.require();
        Page<Course> result = user.isAdmin()
                ? courseRepository.findByActiveTrue(pageRequest)
                : courseRepository.findByTrainerIdAndActiveTrue(user.id(), pageRequest);
        return toPage(result, this::toSummary);
    }

    // GET /api/v1/categories: one page of active categories, A-Z by name.
    public PageResponse<CategoryResponse> listCategories(int page, int size) {
        PageRequest pageRequest = pageRequest(page, size, Sort.by("name").ascending().and(Sort.by("id")));
        return toPage(categoryRepository.findByActiveTrue(pageRequest), CourseQueryService::toCategory);
    }

    // GET /api/v1/courses/{id}: full details with objectives and prerequisites.
    public CourseResponse getCourseDetails(Long courseId) {
        Course course = courseRepository.findById(courseId)
                .filter(Course::isActive)
                .filter(this::canView)
                .orElseThrow(() -> new NotFoundException("Course " + courseId + " was not found"));

        List<CourseObjectiveResponse> objectives = objectiveRepository
                .findByCourse_IdAndActiveTrueOrderByPositionAsc(courseId).stream()
                .map(objective -> new CourseObjectiveResponse(objective.getId(), objective.getPosition(), objective.getText()))
                .toList();

        // Only active links to courses that still exist (not soft-deleted).
        List<CoursePrerequisiteResponse> prerequisites = prerequisiteRepository
                .findByCourse_IdAndActiveTrue(courseId).stream()
                .map(link -> link.getPrerequisiteCourse())
                .filter(Course::isActive)
                .map(required -> new CoursePrerequisiteResponse(required.getId(), required.getTitle()))
                .toList();

        return new CourseResponse(course.getId(), course.getTitle(), course.getDescription(),
                activeCategory(course), trainer(course.getTrainerId()), objectives, prerequisites,
                course.getStatus(), course.isActive(),
                toInstant(course.getCreatedAt()), toInstant(course.getModifiedAt()));
    }

    // ---------- helpers ----------

    private boolean canView(Course course) {
        if (course.getStatus() == CourseStatus.PUBLISHED) {
            return true;
        }
        return currentUser.find()
                .map(user -> user.isAdmin() || isTrainerOf(user, course))
                .orElse(false);
    }

    private static boolean isTrainerOf(AuthenticatedUser user, Course course) {
        return course.getTrainerId() != null && course.getTrainerId().equals(user.id());
    }

    private CourseSummaryResponse toSummary(Course course) {
        return new CourseSummaryResponse(course.getId(), course.getTitle(), course.getDescription(),
                activeCategory(course), trainer(course.getTrainerId()), course.getStatus(), course.isActive());
    }

    // A soft-deleted category is shown as "no category".
    private static CategoryResponse activeCategory(Course course) {
        Category category = course.getCategory();
        return category != null && category.isActive() ? toCategory(category) : null;
    }

    private static CategoryResponse toCategory(Category category) {
        return new CategoryResponse(category.getId(), category.getName());
    }

    // Only the trainer's id and display name: never the email or roles.
    // Asks Module 1 through IdentityService instead of reading the users table.
    private TrainerSummaryResponse trainer(Long trainerId) {
        if (trainerId == null) {
            return null;
        }
        return identityService.findUserById(trainerId)
                .map(user -> new TrainerSummaryResponse(user.id(),
                        (user.firstName() + " " + user.lastName()).trim()))
                .orElse(null);
    }

    private static <E, R> PageResponse<R> toPage(Page<E> page, Function<E, R> mapper) {
        return new PageResponse<>(page.getContent().stream().map(mapper).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }

    private static PageRequest pageRequest(int page, int size, Sort sort) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PAGE",
                    "page must be 0 or more and size must be between 1 and " + MAX_PAGE_SIZE);
        }
        return PageRequest.of(page, size, sort);
    }

    // "Java" -> "%java%". Blank means no text filter (null). The user's own
    // % and _ are escaped with '!' so they are matched literally.
    static String likePattern(String query) {
        if (query == null || query.isBlank()) {
            return null;
        }
        String cleaned = query.trim();
        if (cleaned.length() > MAX_QUERY_LENGTH) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_QUERY",
                    "query must be at most " + MAX_QUERY_LENGTH + " characters");
        }
        String escaped = cleaned.toLowerCase(Locale.ROOT)
                .replace("!", "!!").replace("%", "!%").replace("_", "!_");
        return "%" + escaped + "%";
    }

    // Audit times are stored as UTC LocalDateTime; the API sends an Instant.
    private static Instant toInstant(LocalDateTime time) {
        return time == null ? null : time.toInstant(ZoneOffset.UTC);
    }
}
