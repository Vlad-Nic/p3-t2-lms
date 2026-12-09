package com.revature.p2.team.lms.course.controller;

import com.revature.p2.team.lms.course.dto.CourseResponse;
import com.revature.p2.team.lms.course.dto.CourseSummaryResponse;
import com.revature.p2.team.lms.course.dto.CreateCourseRequest;
import com.revature.p2.team.lms.course.dto.ObjectiveRequest;
import com.revature.p2.team.lms.course.dto.PageResponse;
import com.revature.p2.team.lms.course.dto.PrerequisiteRequest;
import com.revature.p2.team.lms.course.dto.TrainerRequest;
import com.revature.p2.team.lms.course.dto.UpdateCourseRequest;
import com.revature.p2.team.lms.course.service.CourseManagementService;
import com.revature.p2.team.lms.course.service.CourseQueryService;
import com.revature.p2.team.lms.common.exceptions.ApiError;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

// Course endpoints. The shared SecurityConfig requires a valid JWT for /api/v1/**.
//  - Reads (Step 17): any logged-in user. CourseQueryService hides drafts.
//  - Writes (Step 19): @PreAuthorize allows only TRAINER or ADMIN (others get
//    403); CourseManagementService then checks that a trainer owns the course.
// The controller only reads the request and returns DTOs: no rules here.
// @Valid turns a bad body (blank title, ...) into 400 VALIDATION_FAILED.
// Step 21: the @Tag/@Operation/@ApiResponse annotations only describe the
// endpoints in Swagger UI (http://localhost:8080/swagger-ui/index.html).
// They do not change behavior. Every error uses the shared ApiError body.
// The lock icon (JWT Bearer) comes from the team's OpenApiConfig.
@RestController
@RequestMapping("/api/v1/courses")
@Tag(name = "Courses (M2)", description = "Course catalogue for every logged-in user; "
        + "create, edit, publish and archive for trainers (own courses) and admins.")
@ApiResponse(responseCode = "401", description = "Missing, expired or invalid JWT (UNAUTHORIZED)",
        content = @Content(schema = @Schema(implementation = ApiError.class)))
public class CourseController {

    private static final String TRAINER_OR_ADMIN = "hasAnyRole('TRAINER', 'ADMIN')";

    private final CourseQueryService queryService;
    private final CourseManagementService managementService;

    public CourseController(CourseQueryService queryService, CourseManagementService managementService) {
        this.queryService = queryService;
        this.managementService = managementService;
    }

    // ---------- reads (Step 17) ----------

    // GET /api/v1/courses?query=java&categoryId=1&page=0&size=20
    // A non-numeric categoryId/page/size returns 400 from GlobalExceptionHandler.
    @Operation(summary = "Search the course catalogue",
            description = "Published courses only, newest first. Filter by text and/or category.")
    @ApiResponse(responseCode = "200", description = "One page of course summaries")
    @ApiResponse(responseCode = "400", description = "Non-numeric parameter (INVALID_PARAMETER), bad page/size (INVALID_PAGE) or query too long (INVALID_QUERY)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @GetMapping
    public PageResponse<CourseSummaryResponse> searchCatalogue(
            @Parameter(description = "Text to find in the title or description", example = "java")
            @RequestParam(required = false) String query,
            @Parameter(description = "Only courses in this category", example = "1")
            @RequestParam(required = false) Long categoryId,
            @Parameter(description = "Page number, starting at 0") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Courses per page") @RequestParam(defaultValue = "20") int size) {
        return queryService.searchCatalogue(query, categoryId, page, size);
    }

    // GET /api/v1/courses/5 -> details, or 404 when missing or hidden from this user.
    @Operation(summary = "Get one course with objectives and prerequisites",
            description = "Learners see published courses only; drafts are visible to their trainer and admins.")
    @ApiResponse(responseCode = "200", description = "The course")
    @ApiResponse(responseCode = "404", description = "Course not found, or a draft this user cannot see (NOT_FOUND)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @GetMapping("/{courseId}")
    public CourseResponse getCourse(@PathVariable Long courseId) {
        return queryService.getCourseDetails(courseId);
    }

    // ---------- management (Step 19) ----------

    // GET /api/v1/courses/manage -> admin: all courses; trainer: their own. Any status.
    @PreAuthorize(TRAINER_OR_ADMIN)
    @Operation(summary = "List courses I can manage",
            description = "Admin: every course. Trainer: only their own. Includes DRAFT and ARCHIVED.")
    @ApiResponse(responseCode = "200", description = "One page of course summaries")
    @ApiResponse(responseCode = "403", description = "Learners cannot manage courses (FORBIDDEN)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "400", description = "Bad page or size (INVALID_PAGE)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @GetMapping("/manage")
    public PageResponse<CourseSummaryResponse> listManageable(
            @Parameter(description = "Page number, starting at 0") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Courses per page") @RequestParam(defaultValue = "20") int size) {
        return queryService.listManageable(page, size);
    }

    // POST /api/v1/courses -> 201 with the new DRAFT course.
    @PreAuthorize(TRAINER_OR_ADMIN)
    @Operation(summary = "Create a course (starts as DRAFT)",
            description = "A trainer always becomes the course's trainer; an admin may pass trainerId or leave it empty.")
    @ApiResponse(responseCode = "201", description = "The new DRAFT course")
    @ApiResponse(responseCode = "400", description = "Invalid body (VALIDATION_FAILED, MALFORMED_REQUEST, INVALID_COURSE) or trainerId is not an active trainer (NOT_A_TRAINER)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "403", description = "Learners cannot create courses (FORBIDDEN); a trainer passed another trainerId (NOT_COURSE_OWNER)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "Category not found (NOT_FOUND)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CourseResponse create(@Valid @RequestBody CreateCourseRequest request) {
        return managementService.create(request);
    }

    @PreAuthorize(TRAINER_OR_ADMIN)
    @Operation(summary = "Update a course's title, description and category")
    @ApiResponse(responseCode = "200", description = "The updated course")
    @ApiResponse(responseCode = "400", description = "Invalid body (VALIDATION_FAILED with fieldErrors, MALFORMED_REQUEST or INVALID_COURSE)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "403", description = "Not a trainer or admin (FORBIDDEN), or a trainer who does not own this course (NOT_COURSE_OWNER)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "Course not found (NOT_FOUND)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @PutMapping("/{courseId}")
    public CourseResponse update(@PathVariable Long courseId, @Valid @RequestBody UpdateCourseRequest request) {
        return managementService.update(courseId, request);
    }

    // 409 COURSE_NOT_READY lists what is missing (category, trainer, objective).
    @PreAuthorize(TRAINER_OR_ADMIN)
    @Operation(summary = "Publish a course",
            description = "Needs a category, a trainer and at least one objective.")
    @ApiResponse(responseCode = "200", description = "The PUBLISHED course")
    @ApiResponse(responseCode = "403", description = "Not a trainer or admin (FORBIDDEN), or a trainer who does not own this course (NOT_COURSE_OWNER)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "Course not found (NOT_FOUND)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "Not DRAFT (INVALID_STATUS), or missing a category, trainer or objective (COURSE_NOT_READY)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @PatchMapping("/{courseId}/publish")
    public CourseResponse publish(@PathVariable Long courseId) {
        return managementService.publish(courseId);
    }

    @PreAuthorize(TRAINER_OR_ADMIN)
    @Operation(summary = "Archive a course", description = "Only a PUBLISHED course can be archived. Hides it from the catalogue without deleting it.")
    @ApiResponse(responseCode = "200", description = "The ARCHIVED course")
    @ApiResponse(responseCode = "403", description = "Not a trainer or admin (FORBIDDEN), or a trainer who does not own this course (NOT_COURSE_OWNER)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "Course not found (NOT_FOUND)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "Not PUBLISHED (INVALID_STATUS)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @PatchMapping("/{courseId}/archive")
    public CourseResponse archive(@PathVariable Long courseId) {
        return managementService.archive(courseId);
    }

    // 204 No Content. A PUBLISHED course must be archived first (409).
    @PreAuthorize(TRAINER_OR_ADMIN)
    @Operation(summary = "Delete a course (soft delete)", description = "A PUBLISHED course must be archived first.")
    @ApiResponse(responseCode = "204", description = "Deleted")
    @ApiResponse(responseCode = "403", description = "Not a trainer or admin (FORBIDDEN), or a trainer who does not own this course (NOT_COURSE_OWNER)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "Course not found (NOT_FOUND)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "The course is still PUBLISHED (COURSE_PUBLISHED)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @DeleteMapping("/{courseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void softDelete(@PathVariable Long courseId) {
        managementService.softDelete(courseId);
    }

    @PreAuthorize(TRAINER_OR_ADMIN)
    @Operation(summary = "Add a learning objective to the end of the list")
    @ApiResponse(responseCode = "201", description = "The course with its updated objectives")
    @ApiResponse(responseCode = "400", description = "Invalid body (VALIDATION_FAILED with fieldErrors, MALFORMED_REQUEST or INVALID_COURSE)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "403", description = "Not a trainer or admin (FORBIDDEN), or a trainer who does not own this course (NOT_COURSE_OWNER)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "Course not found (NOT_FOUND)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @PostMapping("/{courseId}/objectives")
    @ResponseStatus(HttpStatus.CREATED)
    public CourseResponse addObjective(@PathVariable Long courseId, @Valid @RequestBody ObjectiveRequest request) {
        return managementService.addObjective(courseId, request.text());
    }

    @PreAuthorize(TRAINER_OR_ADMIN)
    @Operation(summary = "Remove a learning objective")
    @ApiResponse(responseCode = "204", description = "Removed")
    @ApiResponse(responseCode = "403", description = "Not a trainer or admin (FORBIDDEN), or a trainer who does not own this course (NOT_COURSE_OWNER)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "A published course must keep one objective (LAST_OBJECTIVE)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "Course or objective not found (NOT_FOUND)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @DeleteMapping("/{courseId}/objectives/{objectiveId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeObjective(@PathVariable Long courseId, @PathVariable Long objectiveId) {
        managementService.removeObjective(courseId, objectiveId);
    }

    @PreAuthorize(TRAINER_OR_ADMIN)
    @Operation(summary = "Add a prerequisite course", description = "A course cannot require itself (400 INVALID_COURSE).")
    @ApiResponse(responseCode = "201", description = "The course with its updated prerequisites")
    @ApiResponse(responseCode = "400", description = "Invalid body (VALIDATION_FAILED with fieldErrors, MALFORMED_REQUEST or INVALID_COURSE)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "403", description = "Not a trainer or admin (FORBIDDEN), or a trainer who does not own this course (NOT_COURSE_OWNER)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "Course or prerequisite course not found (NOT_FOUND)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "Already a prerequisite (PREREQUISITE_EXISTS) or would make a loop (PREREQUISITE_CYCLE)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @PostMapping("/{courseId}/prerequisites")
    @ResponseStatus(HttpStatus.CREATED)
    public CourseResponse addPrerequisite(@PathVariable Long courseId,
                                          @Valid @RequestBody PrerequisiteRequest request) {
        return managementService.addPrerequisite(courseId, request.prerequisiteId());
    }

    @PreAuthorize(TRAINER_OR_ADMIN)
    @Operation(summary = "Remove a prerequisite course")
    @ApiResponse(responseCode = "204", description = "Removed")
    @ApiResponse(responseCode = "403", description = "Not a trainer or admin (FORBIDDEN), or a trainer who does not own this course (NOT_COURSE_OWNER)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "No active prerequisite link (NOT_FOUND)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @DeleteMapping("/{courseId}/prerequisites/{prerequisiteId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removePrerequisite(@PathVariable Long courseId, @PathVariable Long prerequisiteId) {
        managementService.removePrerequisite(courseId, prerequisiteId);
    }

    // Only an admin chooses or changes a course's trainer.
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Assign the course's trainer (admin only)",
            description = "trainerId must be an active user with the TRAINER role (else 400 NOT_A_TRAINER).")
    @ApiResponse(responseCode = "200", description = "The course with its new trainer")
    @ApiResponse(responseCode = "400", description = "Invalid body (VALIDATION_FAILED with fieldErrors, MALFORMED_REQUEST or INVALID_COURSE)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "403", description = "Only admins can assign trainers (FORBIDDEN)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "Course not found (NOT_FOUND)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @PutMapping("/{courseId}/trainer")
    public CourseResponse assignTrainer(@PathVariable Long courseId, @Valid @RequestBody TrainerRequest request) {
        return managementService.assignTrainer(courseId, request.trainerId());
    }
}
