package com.syskan.lms.enrollment.security;

import com.syskan.lms.enrollment.application.AssessmentService;
import com.syskan.lms.enrollment.application.AssessmentProblem;
import com.syskan.lms.enrollment.common.ApiException;
import com.syskan.lms.enrollment.infrastructure.*;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

@Component
public class CourseAccess {
    private final CourseClient courses;
    private final AssessmentService assessments;
    private final QuestionRepository questions;

    public CourseAccess(CourseClient courses, AssessmentService assessments, QuestionRepository questions) {
        this.courses = courses;
        this.assessments = assessments;
        this.questions = questions;
    }

    public UUID userId(JwtAuthenticationToken auth) {
        
        return UUID.fromString(auth.getToken().getSubject());
    }

    // Controllers first enforce ADMIN/TRAINER. ADMIN may manage any existing course;
    // trainers must own it according to the course service, never according to the request body.
    public void requireCourse(UUID courseId, JwtAuthenticationToken auth) {

        CourseClient.CourseReference course = courses.get(courseId, auth.getToken().getTokenValue());
        boolean admin = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));

        if (!admin && !userId(auth).equals(course.trainerId())) {

            throw new ApiException(HttpStatus.FORBIDDEN, "COURSE_OWNERSHIP_REQUIRED", "Only the course owner may manage assessments");
        }
    }

    public void requireAssessment(UUID assessmentId, JwtAuthenticationToken auth) {

        requireCourse(assessments.get(assessmentId).courseId(), auth);
    }

    public void requireQuestion(UUID questionId, JwtAuthenticationToken auth) {

        UUID assessmentId = questions.findByIdAndActiveTrue(questionId)
                .orElseThrow(() -> new AssessmentProblem(AssessmentProblem.Code.NOT_FOUND, "Question not found"))
                .getAssessmentId();

        requireAssessment(assessmentId, auth);
    }
}
