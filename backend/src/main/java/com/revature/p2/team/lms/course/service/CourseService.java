package com.revature.p2.team.lms.course.service;

import com.revature.p2.team.lms.common.exceptions.ApiException;
import com.revature.p2.team.lms.common.exceptions.ConflictException;
import com.revature.p2.team.lms.common.exceptions.NotFoundException;
import com.revature.p2.team.lms.common.security.AuthenticatedUser;
import com.revature.p2.team.lms.common.security.CurrentUser;
import com.revature.p2.team.lms.common.security.RoleName;
import com.revature.p2.team.lms.course.enums.CourseStatus;
import com.revature.p2.team.lms.course.event.CoursePublished;
import com.revature.p2.team.lms.course.model.AuditedEntity;
import com.revature.p2.team.lms.course.model.Category;
import com.revature.p2.team.lms.course.model.Course;
import com.revature.p2.team.lms.course.model.CourseObjective;
import com.revature.p2.team.lms.course.model.CoursePrerequisite;
import com.revature.p2.team.lms.course.repository.CategoryRepository;
import com.revature.p2.team.lms.course.repository.CourseObjectiveRepository;
import com.revature.p2.team.lms.course.repository.CoursePrerequisiteRepository;
import com.revature.p2.team.lms.course.repository.CourseRepository;
import com.revature.p2.team.lms.identity.service.IdentityService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.context.annotation.Primary;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// The course rules (Step 15). Controllers (next step) will call these methods;
// they never touch the repositories directly.
//
// Each rule failure throws an ApiException subclass. The shared
// GlobalExceptionHandler turns it into a JSON error with the right HTTP status.
//
// WHO may call each method (a trainer only for their own course, an admin for
// any course) is checked before these methods run: @PreAuthorize on the
// controller and the ownership check in CourseManagementService (Step 19).
@Service
@Primary
@Transactional
public class CourseService implements CourseStatistics {

    static final int MAX_TITLE_LENGTH = 200;
    static final int MAX_OBJECTIVE_LENGTH = 1000;

    private final CourseRepository courseRepository;
    private final CategoryRepository categoryRepository;
    private final CourseObjectiveRepository objectiveRepository;
    private final CoursePrerequisiteRepository prerequisiteRepository;
    private final IdentityService identityService;
    private final CurrentUser currentUser;
    private final EntityManager entityManager;
    private final ApplicationEventPublisher eventPublisher;

    public CourseService(CourseRepository courseRepository,
                         CategoryRepository categoryRepository,
                         CourseObjectiveRepository objectiveRepository,
                         CoursePrerequisiteRepository prerequisiteRepository,
                         IdentityService identityService,
                         CurrentUser currentUser,
                         EntityManager entityManager,
                         ApplicationEventPublisher eventPublisher) {
        this.courseRepository = courseRepository;
        this.categoryRepository = categoryRepository;
        this.objectiveRepository = objectiveRepository;
        this.prerequisiteRepository = prerequisiteRepository;
        this.identityService = identityService;
        this.currentUser = currentUser;
        this.entityManager = entityManager;
        this.eventPublisher = eventPublisher;
    }

    // ---------- reading ----------

    // An active course, or 404. Soft-deleted courses look like they don't exist.
    @Transactional(readOnly = true)
    public Course getCourse(Long courseId) {
        return courseRepository.findById(courseId)
                .filter(Course::isActive)
                .orElseThrow(() -> new NotFoundException("Course " + courseId + " was not found"));
    }

    // Course writes and ownership checks share this lock until the transaction ends.
    Course getCourseForUpdate(Long courseId) {
        Course course = courseRepository.findActiveForUpdate(courseId)
                .orElseThrow(() -> new NotFoundException("Course " + courseId + " was not found"));
        // A course already managed in this transaction may still have older field values.
        entityManager.refresh(course, LockModeType.PESSIMISTIC_WRITE);
        return course;
    }

    // Used by Module 6's reporting dashboard (through the CourseStatistics interface).
    @Override
    @Transactional(readOnly = true)
    public long countActiveCourses() {
        return courseRepository.countByActiveTrue();
    }

    // ---------- creating and editing ----------

    // Every new course starts as a DRAFT with no category, trainer or objectives.
    public Course createDraft(String title, String description) {
        Course course = new Course(requireTitle(title), requireText(description, "Description"));
        stamp(course);
        return courseRepository.save(course);
    }

    // Category must exist and be active. Allowed in any status.
    public Course assignCategory(Long courseId, Long categoryId) {
        Course course = getCourseForUpdate(courseId);
        Category category = categoryRepository.findById(categoryId)
                .filter(Category::isActive)
                .orElseThrow(() -> new NotFoundException("Category " + categoryId + " was not found"));
        course.setCategory(category);
        stamp(course);
        return courseRepository.save(course);
    }

    // The trainer is a Module 1 user. We only store the id, so we ask the
    // identity module whether that user is active and has the TRAINER role.
    public Course assignTrainer(Long courseId, Long trainerId) {
        Course course = getCourseForUpdate(courseId);
        if (trainerId == null || !identityService.isActiveUserWithRole(trainerId, RoleName.TRAINER)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "NOT_A_TRAINER",
                    "User " + trainerId + " is not an active trainer");
        }
        course.setTrainerId(trainerId);
        stamp(course);
        return courseRepository.save(course);
    }

    // Adds an objective at the end of the list. Positions stay 1..N with no gaps.
    public CourseObjective addObjective(Long courseId, String text) {
        Course course = getCourseForUpdate(courseId);
        String cleaned = requireText(text, "Objective");
        if (cleaned.length() > MAX_OBJECTIVE_LENGTH) {
            throw invalid("Objective must be at most " + MAX_OBJECTIVE_LENGTH + " characters");
        }
        int nextPosition = activeObjectives(courseId).size() + 1;
        CourseObjective objective = new CourseObjective(course, nextPosition, cleaned);
        stamp(objective);
        return objectiveRepository.save(objective);
    }

    // Step 19: change the title, description and (optionally) the category.
    // categoryId == null keeps the current category. Allowed in any status.
    public Course updateDetails(Long courseId, String title, String description, Long categoryId) {
        Course course = getCourseForUpdate(courseId);
        course.setTitle(requireTitle(title));
        course.setDescription(requireText(description, "Description"));
        stamp(course);
        Course saved = courseRepository.save(course);
        return categoryId == null ? saved : assignCategory(courseId, categoryId);
    }

    // Step 19: soft-deletes one objective, then renumbers the others 1..N so
    // there are no gaps. A PUBLISHED course must keep at least one objective.
    public void removeObjective(Long courseId, Long objectiveId) {
        Course course = getCourseForUpdate(courseId);
        List<CourseObjective> objectives = activeObjectives(courseId);
        CourseObjective target = objectives.stream()
                .filter(objective -> objectiveId.equals(objective.getId()))
                .findFirst()
                .orElseThrow(() -> new NotFoundException(
                        "Objective " + objectiveId + " was not found in course " + courseId));
        if (course.getStatus() == CourseStatus.PUBLISHED && objectives.size() == 1) {
            throw new ConflictException("LAST_OBJECTIVE",
                    "A published course must keep at least one objective");
        }
        target.deactivate();
        stamp(target);
        objectiveRepository.save(target);
        int position = 1;
        for (CourseObjective objective : objectives) {
            if (objective != target) {
                objective.setPosition(position++);
                stamp(objective);
                objectiveRepository.save(objective);
            }
        }
    }

    // Step 19: soft delete. A PUBLISHED course is visible to learners, so it
    // must be archived first; DRAFT and ARCHIVED courses can be deleted.
    public void softDelete(Long courseId) {
        Course course = getCourseForUpdate(courseId);
        if (course.getStatus() == CourseStatus.PUBLISHED) {
            throw new ConflictException("COURSE_PUBLISHED",
                    "Archive a published course before deleting it");
        }
        course.deactivate();
        stamp(course);
        courseRepository.save(course);
    }

    // ---------- lifecycle: DRAFT -> PUBLISHED -> ARCHIVED ----------

    // A course can be published only from DRAFT, and only when it has an
    // active category, a trainer, and at least one objective. All missing
    // items are listed in one message so the trainer can fix them together.
    public Course publish(Long courseId) {
        Course course = getCourseForUpdate(courseId);
        if (course.getStatus() != CourseStatus.DRAFT) {
            throw new ConflictException("INVALID_STATUS",
                    "Only a DRAFT course can be published (current status: " + course.getStatus() + ")");
        }
        List<String> missing = new ArrayList<>();
        if (course.getCategory() == null || !course.getCategory().isActive()) {
            missing.add("an active category");
        }
        if (course.getTrainerId() == null) {
            missing.add("a trainer");
        }
        if (activeObjectives(courseId).isEmpty()) {
            missing.add("at least one objective");
        }
        if (!missing.isEmpty()) {
            throw new ConflictException("COURSE_NOT_READY",
                    "Course cannot be published yet. It needs " + String.join(", ", missing));
        }
        course.setStatus(CourseStatus.PUBLISHED);
        stamp(course);
        Course published = courseRepository.save(course);
        eventPublisher.publishEvent(new CoursePublished(courseId, published.getTrainerId(), published.getTitle()));
        return published;
    }

    // Archiving retires a published course from the catalogue. It is not a
    // delete: the row stays active so existing enrolments still point to it.
    public Course archive(Long courseId) {
        Course course = getCourseForUpdate(courseId);
        if (course.getStatus() != CourseStatus.PUBLISHED) {
            throw new ConflictException("INVALID_STATUS",
                    "Only a PUBLISHED course can be archived (current status: " + course.getStatus() + ")");
        }
        course.setStatus(CourseStatus.ARCHIVED);
        stamp(course);
        return courseRepository.save(course);
    }

    // ---------- prerequisites ----------

    // "courseId requires prerequisiteId". Rules:
    //  - a course can't require itself (400)
    //  - the link can't already exist (409)
    //  - the link can't create a loop such as A -> B -> A (409)
    // A link that was removed earlier is reactivated instead of inserted again,
    // because the database keeps the (course, prerequisite) pair unique.
    public CoursePrerequisite addPrerequisite(Long courseId, Long prerequisiteId) {
        if (courseId.equals(prerequisiteId)) {
            throw invalid("A course cannot be its own prerequisite");
        }
        Course course = getCourseForUpdate(courseId);
        Course prerequisite = getCourse(prerequisiteId);

        CoursePrerequisite existing = prerequisiteRepository
                .findByCourse_IdAndPrerequisiteCourse_Id(courseId, prerequisiteId)
                .orElse(null);
        if (existing != null && existing.isActive()) {
            throw new ConflictException("PREREQUISITE_EXISTS",
                    "Course " + prerequisiteId + " is already a prerequisite of course " + courseId);
        }
        if (wouldCreateCycle(courseId, prerequisiteId)) {
            throw new ConflictException("PREREQUISITE_CYCLE",
                    "Adding course " + prerequisiteId + " would create a prerequisite loop");
        }

        CoursePrerequisite link = existing != null ? existing : new CoursePrerequisite(course, prerequisite);
        link.reactivate();
        stamp(link);
        return prerequisiteRepository.save(link);
    }

    // Soft-deletes the link. 404 if there is no active link to remove.
    public void removePrerequisite(Long courseId, Long prerequisiteId) {
        getCourseForUpdate(courseId);
        CoursePrerequisite link = prerequisiteRepository
                .findByCourse_IdAndPrerequisiteCourse_Id(courseId, prerequisiteId)
                .filter(CoursePrerequisite::isActive)
                .orElseThrow(() -> new NotFoundException(
                        "Course " + prerequisiteId + " is not a prerequisite of course " + courseId));
        link.deactivate();
        stamp(link);
        prerequisiteRepository.save(link);
    }

    // Loop check: start at the new prerequisite and walk through ITS active
    // prerequisites, then theirs, and so on. If the walk ever reaches the
    // original course, adding the link would close a loop.
    // "visited" stops the walk from going round an old loop forever.
    private boolean wouldCreateCycle(Long courseId, Long prerequisiteId) {
        Deque<Long> toVisit = new ArrayDeque<>();
        Set<Long> visited = new HashSet<>();
        toVisit.push(prerequisiteId);
        while (!toVisit.isEmpty()) {
            Long current = toVisit.pop();
            if (current.equals(courseId)) {
                return true;
            }
            if (visited.add(current)) {
                for (CoursePrerequisite link : prerequisiteRepository.findByCourse_IdAndActiveTrue(current)) {
                    toVisit.push(link.getPrerequisiteCourse().getId());
                }
            }
        }
        return false;
    }

    // ---------- helpers ----------

    private List<CourseObjective> activeObjectives(Long courseId) {
        return objectiveRepository.findByCourse_IdAndActiveTrueOrderByPositionAsc(courseId);
    }

    // Records who made the change: the logged-in user's email, or "system"
    // when there is no logged-in user (for example a startup job).
    private void stamp(AuditedEntity entity) {
        String who = currentUser.find().map(AuthenticatedUser::email).orElse("system");
        entity.recordChangeBy(who);
    }

    private static String requireTitle(String title) {
        String cleaned = requireText(title, "Title");
        if (cleaned.length() > MAX_TITLE_LENGTH) {
            throw invalid("Title must be at most " + MAX_TITLE_LENGTH + " characters");
        }
        return cleaned;
    }

    // Trims the text and rejects null or blank values.
    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw invalid(field + " is required");
        }
        return value.trim();
    }

    private static ApiException invalid(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_COURSE", message);
    }
}
