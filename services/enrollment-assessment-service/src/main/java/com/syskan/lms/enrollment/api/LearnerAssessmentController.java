package com.syskan.lms.enrollment.api;

import com.syskan.lms.enrollment.application.AssessmentSubmissionService;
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
@PreAuthorize("hasRole('LEARNER')")
public class LearnerAssessmentController {

    private final AssessmentSubmissionService submissions;
    private final CourseAccess access;

    public LearnerAssessmentController(AssessmentSubmissionService submissions, CourseAccess access) {

        this.submissions = submissions;
        this.access = access;
    }

    @GetMapping("/courses/{courseId}/learner-assessments")
    public List<AssessmentResponse> list(@PathVariable UUID courseId, JwtAuthenticationToken auth) {

        return submissions.listPublished(courseId, access.userId(auth));
    }

    @GetMapping("/learner-assessments/{id}")
    public LearnerDetail detail(@PathVariable UUID id, JwtAuthenticationToken auth) {

        return submissions.learnerDetail(id, access.userId(auth));
    }

    @PostMapping("/assessments/{id}/attempts")
    @ResponseStatus(HttpStatus.CREATED)
    public AttemptResponse submit(@PathVariable UUID id, @Valid @RequestBody SubmissionRequest request,
                                  JwtAuthenticationToken auth) {

        return submissions.submit(id, access.userId(auth), request);
    }

    @GetMapping("/attempts")
    public List<AttemptResponse> history(JwtAuthenticationToken auth) {

        return submissions.history(access.userId(auth));
    }

    @GetMapping("/attempts/{id}")
    public AttemptResponse attempt(@PathVariable UUID id, JwtAuthenticationToken auth) {
        
        return submissions.getAttempt(id, access.userId(auth));
    }
}
