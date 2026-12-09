package com.revature.p2.team.lms.course.service;

import com.revature.p2.team.lms.common.exceptions.ApiException;
import com.revature.p2.team.lms.common.security.AuthenticatedUser;
import com.revature.p2.team.lms.common.security.CurrentUser;
import com.revature.p2.team.lms.course.dto.CourseResponse;
import com.revature.p2.team.lms.course.dto.CreateCourseRequest;
import com.revature.p2.team.lms.course.dto.UpdateCourseRequest;
import com.revature.p2.team.lms.course.model.Course;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

// Step 19: the "who may change this course" layer for the write endpoints.
//  - The controller's @PreAuthorize already allows only TRAINER or ADMIN.
//  - Here: an ADMIN may change any course; a TRAINER only a course whose
//    trainerId is their own user id. Anyone else gets 403 NOT_COURSE_OWNER.
// The rules themselves (publish needs an objective, no prerequisite loops, ...)
// stay in CourseService. Every method returns the updated course as the same
// CourseResponse that GET /api/v1/courses/{id} returns, so the page can refresh.
// @Transactional: if any step fails, nothing from that request is saved.
@Service
@Transactional
public class CourseManagementService {

    private final CourseService courseService;
    private final CourseQueryService queryService;
    private final CurrentUser currentUser;

    public CourseManagementService(CourseService courseService,
                                   CourseQueryService queryService,
                                   CurrentUser currentUser) {
        this.courseService = courseService;
        this.queryService = queryService;
        this.currentUser = currentUser;
    }

    // A trainer always becomes the course's trainer. An admin may pick one
    // (checked by CourseService.assignTrainer) or leave it empty for now.
    public CourseResponse create(CreateCourseRequest request) {
        AuthenticatedUser user = currentUser.require();
        Long trainerId = user.isAdmin() ? request.trainerId() : user.id();
        if (!user.isAdmin() && request.trainerId() != null && !request.trainerId().equals(user.id())) {
            throw forbidden("A trainer can only create courses for themselves");
        }

        Long courseId = courseService.createDraft(request.title(), request.description()).getId();
        if (trainerId != null) {
            courseService.assignTrainer(courseId, trainerId);
        }
        if (request.categoryId() != null) {
            courseService.assignCategory(courseId, request.categoryId());
        }
        List<String> objectives = request.objectives() == null ? List.of() : request.objectives();
        for (String text : objectives) {
            courseService.addObjective(courseId, text);
        }
        return queryService.getCourseDetails(courseId);
    }

    public CourseResponse update(Long courseId, UpdateCourseRequest request) {
        requireCanManage(courseId);
        courseService.updateDetails(courseId, request.title(), request.description(), request.categoryId());
        return queryService.getCourseDetails(courseId);
    }

    public CourseResponse publish(Long courseId) {
        requireCanManage(courseId);
        courseService.publish(courseId);
        return queryService.getCourseDetails(courseId);
    }

    public CourseResponse archive(Long courseId) {
        requireCanManage(courseId);
        courseService.archive(courseId);
        return queryService.getCourseDetails(courseId);
    }

    public void softDelete(Long courseId) {
        requireCanManage(courseId);
        courseService.softDelete(courseId);
    }

    public CourseResponse addObjective(Long courseId, String text) {
        requireCanManage(courseId);
        courseService.addObjective(courseId, text);
        return queryService.getCourseDetails(courseId);
    }

    public void removeObjective(Long courseId, Long objectiveId) {
        requireCanManage(courseId);
        courseService.removeObjective(courseId, objectiveId);
    }

    public CourseResponse addPrerequisite(Long courseId, Long prerequisiteId) {
        requireCanManage(courseId);
        courseService.addPrerequisite(courseId, prerequisiteId);
        return queryService.getCourseDetails(courseId);
    }

    public void removePrerequisite(Long courseId, Long prerequisiteId) {
        requireCanManage(courseId);
        courseService.removePrerequisite(courseId, prerequisiteId);
    }

    // Admin only (checked by @PreAuthorize on the controller).
    public CourseResponse assignTrainer(Long courseId, Long trainerId) {
        courseService.assignTrainer(courseId, trainerId);
        return queryService.getCourseDetails(courseId);
    }

    // 404 first (missing or deleted course), then 403 (not your course).
    private void requireCanManage(Long courseId) {
        Course course = courseService.getCourseForUpdate(courseId);
        AuthenticatedUser user = currentUser.require();
        boolean owner = course.getTrainerId() != null && course.getTrainerId().equals(user.id());
        if (!user.isAdmin() && !owner) {
            throw forbidden("Only the course's trainer or an admin can change this course");
        }
    }

    private static ApiException forbidden(String message) {
        return new ApiException(HttpStatus.FORBIDDEN, "NOT_COURSE_OWNER", message);
    }
}
