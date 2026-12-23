package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.application.AssessmentDtos.*;
import com.syskan.lms.enrollment.domain.*;
import com.syskan.lms.enrollment.infrastructure.*;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.*;
import static com.syskan.lms.enrollment.application.AssessmentProblem.Code.*;
import static com.syskan.lms.enrollment.application.QuestionRules.require;

@Service
@Transactional
public class AssessmentSubmissionService {

    private final AssessmentService assessments;
    private final QuestionRepository questions;
    private final EnrollmentRepository enrollments;
    private final AssessmentAttemptRepository attempts;
    private final AssessmentJson json;
    private final QuestionRules rules;
    private final OutboxWriter outbox;

    private static final Set<EnrollmentStatus> VIEW_STATUSES = Set.of(EnrollmentStatus.CONFIRMED,
            EnrollmentStatus.COMPLETED);

    public AssessmentSubmissionService(AssessmentService assessments, QuestionRepository questions,
            EnrollmentRepository enrollments, AssessmentAttemptRepository attempts,
            AssessmentJson json, QuestionRules rules, OutboxWriter outbox) {

        this.assessments = assessments;
        this.questions = questions;
        this.enrollments = enrollments;
        this.attempts = attempts;
        this.json = json;
        this.rules = rules;
        this.outbox = outbox;
    }

    @Transactional(readOnly = true)
    public LearnerDetail learnerDetail(UUID assessmentId, UUID learnerId) {

        Assessment a = assessments.entity(assessmentId);
        requirePublished(a);
        eligibleEnrollment(learnerId, a.getCourseId(), VIEW_STATUSES);

        List<LearnerQuestion> views = questions.findByAssessmentIdAndActiveTrueOrderByPositionAsc(assessmentId)
                .stream().map(q -> new LearnerQuestion(q.getId(), q.getPosition(), q.getPrompt(),
                        q.getType(), q.getPoints(), json.options(q.getOptions())))
                .toList();

        return new LearnerDetail(AssessmentResponse.from(a), views);
    }

    @Transactional(readOnly = true)
    public List<AssessmentResponse> listPublished(UUID courseId, UUID learnerId) {

        eligibleEnrollment(learnerId, courseId, VIEW_STATUSES);

        return assessments.list(courseId).stream()
                .filter(a -> a.status() == AssessmentStatus.PUBLISHED).toList();
    }

    public AttemptResponse submit(UUID assessmentId, UUID learnerId, SubmissionRequest request) {

        Assessment a = assessments.entity(assessmentId);
        requirePublished(a);

        // Serialize submission against the completion transition for the same enrollment.
        Enrollment enrollment = enrollments.findByLearnerCourseStatusForUpdate(
                learnerId, a.getCourseId(), EnrollmentStatus.CONFIRMED)
                .orElseThrow(() -> new AssessmentProblem(ENROLLMENT_REQUIRED,
                        "Confirmed enrollment required to submit"));
        List<Question> active = questions.findByAssessmentIdAndActiveTrueOrderByPositionAsc(assessmentId);

        // Revalidate stored questions before grading, protecting against inconsistent
        // data.
        rules.validatePublication(active);
        Map<UUID, List<UUID>> submitted = index(request);
        Set<UUID> expected = new HashSet<>();

        active.forEach(q -> expected.add(q.getId()));
        require(expected.equals(submitted.keySet()), INVALID_INPUT, "Answer every question exactly once");

        int score = 0;
        int max = 0;
        List<GradedAnswer> graded = new ArrayList<>();

        for (Question q : active) {

            List<UUID> selected = submitted.get(q.getId());
            Set<UUID> selectedSet = new HashSet<>(selected);

            require(selectedSet.size() == selected.size(), INVALID_INPUT, "Duplicate selected option");
            require(!selected.isEmpty(), INVALID_INPUT, "Select at least one option");

            if (q.getType() != QuestionType.MULTI_CHOICE) {

                require(selected.size() == 1, INVALID_INPUT, "Select exactly one option");
            }

            Map<UUID, String> labels = new HashMap<>();
            json.options(q.getOptions()).forEach(o -> labels.put(o.id(), o.text()));
            require(labels.keySet().containsAll(selected), INVALID_INPUT, "Option does not belong to question");
            int awarded = selectedSet.equals(new HashSet<>(json.correctAnswers(q.getCorrectAnswers())))
                    ? q.getPoints()
                    : 0;
            score += awarded;
            max += q.getPoints();
            graded.add(new GradedAnswer(q.getId(), q.getPrompt(), List.copyOf(selected),
                    selected.stream().map(labels::get).toList(), awarded, q.getPoints()));
        }

        // Exact percentage comparison, using long to avoid overflow and floating-point
        // rounding.
        AssessmentAttempt saved = attempts.save(
                new AssessmentAttempt(
                        a.getId(),
                        enrollment.getId(),
                        learnerId,
                        score,
                        max,
                        a.getPassMark(),
                        json.write(graded),
                        Instant.now()));

        String traceId = MDC.get("traceId");
        if (traceId == null || traceId.isBlank()) {
            traceId = UUID.randomUUID().toString().replace("-", "");
        }
        outbox.append(learnerId, "AssessmentAttempt", saved.getId(),
                MessagingEventType.ASSESSMENT_GRADED, traceId,
                Map.of("attemptId", saved.getId(), "assessmentId", a.getId(),
                        "enrollmentId", enrollment.getId(), "learnerId", learnerId,
                        "courseId", a.getCourseId(), "score", saved.getScore(),
                        "maxScore", saved.getMaxScore(), "passed", saved.isPassed()));

        return response(saved);
    }

    @Transactional(readOnly = true)
    public List<AttemptResponse> history(UUID learnerId) {

        return attempts.findByLearnerIdOrderBySubmittedAtDesc(learnerId).stream().map(this::response).toList();
    }

    @Transactional(readOnly = true)
    public AttemptResponse getAttempt(UUID attemptId, UUID learnerId) {

        return response(attempts.findByIdAndLearnerId(attemptId, learnerId)
                .orElseThrow(() -> new AssessmentProblem(NOT_FOUND, "Attempt not found")));
    }

    // Trainer/admin authorization is added with the REST layer. No public endpoint
    // yet.
    @Transactional(readOnly = true)
    public List<AttemptResponse> results(UUID assessmentId) {

        Assessment a = assessments.entity(assessmentId);
        require(a.getStatus() != AssessmentStatus.DRAFT, INVALID_STATE, "Draft assessments have no results");

        return attempts.findByAssessmentIdOrderBySubmittedAtDesc(assessmentId).stream().map(this::response).toList();
    }

    private void requirePublished(Assessment a) {

        require(a.getStatus() == AssessmentStatus.PUBLISHED, INVALID_STATE, "Assessment is not published");
    }

    private Enrollment eligibleEnrollment(
            UUID learnerId,
            UUID courseId,
            Set<EnrollmentStatus> allowed) {

        return enrollments
                .findByLearnerIdAndCourseIdAndStatusIn(
                        learnerId, courseId, allowed)
                .orElseThrow(() -> new AssessmentProblem(
                        ENROLLMENT_REQUIRED,
                        "Confirmed or completed enrollment required to view"));
    }

    private Map<UUID, List<UUID>> index(SubmissionRequest request) {

        require(request != null, INVALID_INPUT, "Submission is required");
        require(request.answers() != null, INVALID_INPUT, "Answers are required");
        require(!request.answers().isEmpty(), INVALID_INPUT, "Submit at least one answer");

        Map<UUID, List<UUID>> indexed = new HashMap<>();

        for (AnswerSubmission answer : request.answers()) {

            require(answer != null, INVALID_INPUT, "Answer is required");
            require(answer.questionId() != null, INVALID_INPUT, "Question ID is required");
            require(answer.selectedOptionIds() != null, INVALID_INPUT, "Selected options are required");
            require(answer.selectedOptionIds().stream().noneMatch(Objects::isNull), INVALID_INPUT,
                    "Option ID is required");
            require(indexed.putIfAbsent(answer.questionId(), answer.selectedOptionIds()) == null,
                    INVALID_INPUT, "Duplicate answer for question");
        }

        return indexed;
    }

    private AttemptResponse response(AssessmentAttempt a) {

        return new AttemptResponse(a.getId(), a.getAssessmentId(), a.getEnrollmentId(), a.getLearnerId(),
                a.getScore(), a.getMaxScore(), a.isPassed(), a.getSubmittedAt(), json.gradedAnswers(a.getAnswers()));
    }
}
