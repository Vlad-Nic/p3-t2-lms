package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.application.AssessmentDtos.*;
import com.syskan.lms.enrollment.domain.*;
import com.syskan.lms.enrollment.infrastructure.QuestionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import static com.syskan.lms.enrollment.application.AssessmentProblem.Code.*;
import static com.syskan.lms.enrollment.application.QuestionRules.require;

@Service
@Transactional
public class QuestionService {
    private final AssessmentService assessments;
    private final QuestionRepository questions;
    private final QuestionRules rules;
    private final AssessmentJson json;

    public QuestionService(AssessmentService assessments, QuestionRepository questions,
                           QuestionRules rules, AssessmentJson json) {
        this.assessments = assessments;
        this.questions = questions;
        this.rules = rules;
        this.json = json;
    }

    public TrainerQuestion add(UUID assessmentId, UUID creatorId, QuestionRequest request) {
        assessments.questionEditParent(assessmentId);
        require(creatorId != null, INVALID_INPUT, "Creator is required");
        rules.validateDraft(request);
        Question question = new Question(assessmentId, request.position(), request.prompt().trim(),
                request.type(), json.write(request.options()), json.write(request.correctAnswers()),
                QuestionSource.MANUAL, request.points(), creatorId);
        return trainerView(questions.save(question));
    }

    /** The model call happened outside this transaction. Recheck the parent and append atomically. */
    public List<TrainerQuestion> addAiDrafts(UUID assessmentId, UUID creatorId,
                                             UUID courseId, List<AiDraftParser.Generated> drafts) {
        Assessment parent = assessments.questionEditParent(assessmentId);
        require(parent.getCourseId().equals(courseId), INVALID_STATE, "Assessment course changed");
        require(creatorId != null, INVALID_INPUT, "Creator is required");
        int position = questions.findByAssessmentIdAndActiveTrueOrderByPositionAsc(assessmentId)
                .stream().mapToInt(Question::getPosition).max().orElse(0);
        require(position <= Integer.MAX_VALUE - drafts.size(), INVALID_CONFIGURATION, "Question positions exhausted");
        List<TrainerQuestion> result = new ArrayList<>();
        for (AiDraftParser.Generated draft : drafts) {
            List<Option> options = draft.options().stream().map(text -> new Option(UUID.randomUUID(), text)).toList();
            List<UUID> answers = List.of(options.get(draft.correctIndex()).id());
            Question question = new Question(assessmentId, ++position, draft.prompt(), QuestionType.SINGLE_CHOICE,
                    json.write(options), json.write(answers), QuestionSource.AI_DRAFT, 1, creatorId);
            rules.validateReady(question);
            result.add(trainerView(questions.save(question)));
        }
        return List.copyOf(result);
    }

    public TrainerQuestion approveAiDraft(UUID id) {
        Question question = editable(id);
        require(question.getSource() == QuestionSource.AI_DRAFT, INVALID_STATE, "Only AI drafts require approval");
        rules.validateReady(question);
        question.approve();
        return trainerView(questions.save(question));
    }

    @Transactional(readOnly = true)
    public List<TrainerQuestion> list(UUID assessmentId) {
        assessments.entity(assessmentId);
        return questions.findByAssessmentIdAndActiveTrueOrderByPositionAsc(assessmentId)
                .stream().map(this::trainerView).toList();
    }

    @Transactional(readOnly = true)
    public TrainerDetail trainerDetail(UUID assessmentId) {
        return new TrainerDetail(assessments.get(assessmentId), list(assessmentId));
    }

    public TrainerQuestion update(UUID id, QuestionRequest request) {
        Question question = editable(id);
        rules.validateDraft(request);
        question.edit(request.position(), request.prompt().trim(), request.type(),
                json.write(request.options()), json.write(request.correctAnswers()), request.points());
        return trainerView(questions.save(question));
    }

    public void delete(UUID id) {
        Question question = editable(id);
        question.deactivate();
        questions.save(question);
    }

    private Question editable(UUID id) {
        Question q = questions.findByIdAndActiveTrue(id)
                .orElseThrow(() -> new AssessmentProblem(NOT_FOUND, "Question not found"));
        assessments.questionEditParent(q.getAssessmentId());
        return q;
    }

    private TrainerQuestion trainerView(Question q) {
        return new TrainerQuestion(q.getId(), q.getPosition(), q.getPrompt(), q.getType(), q.getPoints(),
                json.options(q.getOptions()), json.correctAnswers(q.getCorrectAnswers()),
                q.getSource(), q.getStatus());
    }
}
