package com.syskan.lms.enrollment.api;

import com.syskan.lms.enrollment.application.*;
import com.syskan.lms.enrollment.application.AssessmentDtos.*;
import com.syskan.lms.enrollment.security.CourseAccess;

import jakarta.validation.Valid;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
@PreAuthorize("hasAnyRole('TRAINER','ADMIN')")
public class AssessmentController {
    
    private final AssessmentService assessments;
    private final QuestionService questions;
    private final AssessmentSubmissionService submissions;
    private final CourseAccess access;

    public AssessmentController(AssessmentService assessments, QuestionService questions,
                                AssessmentSubmissionService submissions, CourseAccess access) {

        this.assessments = assessments;
        this.questions = questions;
        this.submissions = submissions;
        this.access = access;
    }

    @PostMapping("/courses/{courseId}/assessments")
    @ResponseStatus(HttpStatus.CREATED)
    public AssessmentResponse create(@PathVariable UUID courseId, @Valid @RequestBody AssessmentRequest request,
                                     JwtAuthenticationToken auth) {

        access.requireCourse(courseId, auth);
        return assessments.create(courseId, access.userId(auth), request);
    }

    @GetMapping("/courses/{courseId}/assessments")
    public List<AssessmentResponse> list(@PathVariable UUID courseId, JwtAuthenticationToken auth) {

        access.requireCourse(courseId, auth);
        return assessments.list(courseId);
    }

    @GetMapping("/assessments/{id}")
    public TrainerDetail detail(@PathVariable UUID id, JwtAuthenticationToken auth) {

        access.requireAssessment(id, auth);
        return questions.trainerDetail(id);
    }

    @PutMapping("/assessments/{id}")
    public AssessmentResponse update(@PathVariable UUID id, @Valid @RequestBody AssessmentRequest request,
                                     JwtAuthenticationToken auth) {

        access.requireAssessment(id, auth);
        return assessments.update(id, request);
    }

    @DeleteMapping("/assessments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id, JwtAuthenticationToken auth) {

        access.requireAssessment(id, auth);
        assessments.delete(id);
    }

    @PostMapping("/assessments/{id}/publish")
    public AssessmentResponse publish(@PathVariable UUID id, JwtAuthenticationToken auth) {

        access.requireAssessment(id, auth);
        return assessments.publish(id);
    }

    @PostMapping("/assessments/{id}/close")
    public AssessmentResponse close(@PathVariable UUID id, JwtAuthenticationToken auth) {

        access.requireAssessment(id, auth);
        return assessments.close(id);
    }

    @PostMapping("/assessments/{id}/questions")
    @ResponseStatus(HttpStatus.CREATED)
    public TrainerQuestion addQuestion(@PathVariable UUID id, @Valid @RequestBody QuestionRequest request,
                                       JwtAuthenticationToken auth) {

        access.requireAssessment(id, auth);
        return questions.add(id, access.userId(auth), request);
    }

    @GetMapping("/assessments/{id}/questions")
    public List<TrainerQuestion> listQuestions(@PathVariable UUID id, JwtAuthenticationToken auth) {

        access.requireAssessment(id, auth);
        return questions.list(id);
    }

    @PutMapping("/questions/{id}")
    public TrainerQuestion editQuestion(@PathVariable UUID id, @Valid @RequestBody QuestionRequest request,
                                          JwtAuthenticationToken auth) {

        access.requireQuestion(id, auth);
        return questions.update(id, request);
    }

    @DeleteMapping("/questions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteQuestion(@PathVariable UUID id, JwtAuthenticationToken auth) {

        access.requireQuestion(id, auth);
        questions.delete(id);
    }

    @GetMapping("/assessments/{id}/results")
    public List<AttemptResponse> results(@PathVariable UUID id, JwtAuthenticationToken auth) {
        
        access.requireAssessment(id, auth);
        return submissions.results(id);
    }
}
