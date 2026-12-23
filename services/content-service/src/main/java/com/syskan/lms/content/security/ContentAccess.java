package com.syskan.lms.content.security;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import com.syskan.lms.content.common.exception.ApiException;
import com.syskan.lms.content.common.exception.ResourceNotFoundException;
import com.syskan.lms.content.domain.CourseModule;
import com.syskan.lms.content.infrastructure.CourseClient;
import com.syskan.lms.content.infrastructure.CourseModuleRepository;
import com.syskan.lms.content.infrastructure.EnrollmentClient;
import com.syskan.lms.content.infrastructure.LessonRepository;

@Component
public class ContentAccess {

    private final CourseClient courseClient;
    private final EnrollmentClient enrollmentClient;
    private final CourseModuleRepository courseModuleRepository;
    private final LessonRepository lessonRepository;

    public ContentAccess(
            CourseClient courseClient,
            EnrollmentClient enrollmentClient,
            CourseModuleRepository courseModuleRepository,
            LessonRepository lessonRepository) {
        this.courseClient = courseClient;
        this.enrollmentClient = enrollmentClient;
        this.courseModuleRepository = courseModuleRepository;
        this.lessonRepository = lessonRepository;
    }

    public UUID userId(JwtAuthenticationToken auth) {
        return UUID.fromString(auth.getToken().getSubject());
    }

    public boolean isAdmin(JwtAuthenticationToken auth) {
        return auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
    }

    public boolean isTrainer(JwtAuthenticationToken auth) {
        return auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_TRAINER"));
    }

    public boolean isLearner(JwtAuthenticationToken auth) {
        return auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_LEARNER"));
    }

    public UUID requireExistingModule(UUID moduleId) {
        CourseModule module = courseModuleRepository.findById(moduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Module not found: " + moduleId));
        return module.getCourseId();
    }

    public UUID requireExistingLesson(UUID lessonId) {
        return lessonRepository.findCourseIdByLessonId(lessonId)
                .orElseThrow(() -> new ResourceNotFoundException("Lesson not found: " + lessonId));
    }

    public void requireCourseManager(UUID courseId, JwtAuthenticationToken auth) {
        if (isAdmin(auth)) {
            return;
        }

        if (!isTrainer(auth)) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "TRAINER_OR_ADMIN_REQUIRED",
                    "Trainer or administrator role required"
            );
        }

        CourseClient.CourseReference course = courseClient.get(courseId, auth.getToken().getTokenValue());

        if (course == null || course.trainerId() == null) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "COURSE_LOOKUP_FAILED",
                    "Unable to verify course ownership"
            );
        }

        if (!userId(auth).equals(course.trainerId())) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "COURSE_OWNERSHIP_REQUIRED",
                    "Only the course owner may manage content"
            );
        }
    }

    public void requireModuleManager(UUID moduleId, JwtAuthenticationToken auth) {
        UUID courseId = requireExistingModule(moduleId);
        requireCourseManager(courseId, auth);
    }

    public void requireLessonManager(UUID lessonId, JwtAuthenticationToken auth) {
        UUID courseId = requireExistingLesson(lessonId);
        requireCourseManager(courseId, auth);
    }

    public void requireLearnerSelf(UUID learnerId, JwtAuthenticationToken auth) {
        if (!userId(auth).equals(learnerId)) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "LEARNER_SELF_REQUIRED",
                    "Learners may only update their own progress"
            );
        }
    }

    public void requireEnrollment(UUID courseId, JwtAuthenticationToken auth) {
        boolean enrolled = enrollmentClient.isEnrolled(courseId, auth.getToken().getTokenValue());

        if (!enrolled) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "ENROLLMENT_REQUIRED",
                    "Learner must be enrolled in the course"
            );
        }
    }

    public void requireCourseViewAccess(UUID learnerId, UUID courseId, JwtAuthenticationToken auth) {
        if (isAdmin(auth)) {
            return;
        }

        if (isTrainer(auth)) {
            CourseClient.CourseReference course = courseClient.get(courseId, auth.getToken().getTokenValue());

            if (course == null || course.trainerId() == null || !userId(auth).equals(course.trainerId())) {
                throw new ApiException(
                        HttpStatus.FORBIDDEN,
                        "COURSE_OWNERSHIP_REQUIRED",
                        "Only the course owner may view this course as trainer"
                );
            }
            return;
        }

        if (isLearner(auth)) {
            requireLearnerSelf(learnerId, auth);
            requireEnrollment(courseId, auth);
            return;
        }

        throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Access denied");
    }

    public void requireCourseContentAccess(UUID courseId, JwtAuthenticationToken auth) {
        if (isAdmin(auth)) {
            return;
        }

        if (isTrainer(auth)) {
            CourseClient.CourseReference course = courseClient.get(courseId, auth.getToken().getTokenValue());

            if (course == null || course.trainerId() == null || !userId(auth).equals(course.trainerId())) {
                throw new ApiException(
                        HttpStatus.FORBIDDEN,
                        "COURSE_OWNERSHIP_REQUIRED",
                        "Only the course owner may view this course as trainer"
                );
            }
            return;
        }

        if (isLearner(auth)) {
            requireEnrollment(courseId, auth);
            return;
        }

        throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Access denied");
    }

    public void requireLearnerProgressUpdateAccess(UUID learnerId, UUID lessonId, JwtAuthenticationToken auth) {
        if (!isLearner(auth)) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "LEARNER_REQUIRED",
                    "Only enrolled learners may update lesson progress"
            );
        }

        requireLearnerSelf(learnerId, auth);

        UUID courseId = requireExistingLesson(lessonId);
        requireEnrollment(courseId, auth);
    }
}