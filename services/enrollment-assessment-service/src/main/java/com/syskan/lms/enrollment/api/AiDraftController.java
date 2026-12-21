package com.syskan.lms.enrollment.api;

import com.syskan.lms.enrollment.application.AiDraftService;
import com.syskan.lms.enrollment.application.AssessmentDtos.TrainerQuestion;
import com.syskan.lms.enrollment.application.QuestionService;
import com.syskan.lms.enrollment.security.CourseAccess;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@PreAuthorize("hasRole('TRAINER')")
public class AiDraftController {
    private final AiDraftService drafts;
    private final QuestionService questions;
    private final CourseAccess access;

    public AiDraftController(AiDraftService drafts, QuestionService questions, CourseAccess access) {
        this.drafts = drafts;
        this.questions = questions;
        this.access = access;
    }

    public record DraftRequest(@NotNull UUID lessonId, @Min(1) @Max(5) int count) {}

    @PostMapping("/assessments/{id}/questions/ai-draft")
    public List<TrainerQuestion> draft(@PathVariable UUID id, @Valid @RequestBody DraftRequest request,
                                      JwtAuthenticationToken auth) {
        access.requireAssessment(id, auth);
        return drafts.draft(id, access.userId(auth), request.lessonId(), request.count(), auth.getToken().getTokenValue());
    }

    @PostMapping("/questions/{id}/approve")
    public TrainerQuestion approve(@PathVariable UUID id, JwtAuthenticationToken auth) {
        access.requireQuestion(id, auth);
        return questions.approveAiDraft(id);
    }
}
