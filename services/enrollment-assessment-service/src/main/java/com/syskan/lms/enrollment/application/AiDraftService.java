package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.application.AssessmentDtos.TrainerQuestion;
import com.syskan.lms.enrollment.common.ApiException;
import com.syskan.lms.enrollment.domain.AssessmentStatus;
import com.syskan.lms.enrollment.infrastructure.LessonContentClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.UUID;

@Service
public class AiDraftService {
    private final AssessmentService assessments;
    private final QuestionService questions;
    private final LessonContentClient content;
    private final SpringAiQuestionGenerator generator;
    private final AiDraftParser parser;
    private final AiDependencyGuard guard;
    private final boolean enabled;

    public AiDraftService(AssessmentService assessments, QuestionService questions, LessonContentClient content,
                          SpringAiQuestionGenerator generator, AiDraftParser parser, AiDependencyGuard guard,
                          @Value("${lms.ai.enabled:false}") boolean enabled) {
        this.assessments = assessments;
        this.questions = questions;
        this.content = content;
        this.generator = generator;
        this.parser = parser;
        this.guard = guard;
        this.enabled = enabled;
    }

    // No transaction during HTTP or model calls. Persist all drafts in one short transaction.
    public List<TrainerQuestion> draft(UUID assessmentId, UUID actor, UUID lessonId, int count, String token) {
        if (!enabled) throw AiDraftParser.unavailable();
        if (lessonId == null || count < 1 || count > 5)
            throw new AssessmentProblem(AssessmentProblem.Code.INVALID_INPUT, "Choose a lesson and 1-5 questions");
        var assessment = assessments.get(assessmentId);
        if (assessment.status() != AssessmentStatus.DRAFT)
            throw new AssessmentProblem(AssessmentProblem.Code.INVALID_STATE, "Only draft assessments may be edited");
        var lesson = guard.lesson(() -> content.get(lessonId, token));
        if (!assessment.courseId().equals(lesson.courseId()))
            throw new ApiException(HttpStatus.FORBIDDEN, "LESSON_COURSE_MISMATCH", "Lesson belongs to another course");
        String body = lesson.bodyText();
        if (body == null || body.isBlank() || body.length() > 8000)
            throw new AssessmentProblem(AssessmentProblem.Code.INVALID_INPUT, "Lesson text must contain 1-8000 characters");
        var drafts = guard.call("ai-model", () -> parser.parse(generator.generate(body, count), count));
        return questions.addAiDrafts(assessmentId, actor, assessment.courseId(), drafts);
    }
}
