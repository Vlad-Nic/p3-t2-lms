package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.application.AssessmentDtos.*;
import com.syskan.lms.enrollment.domain.*;
import com.syskan.lms.enrollment.infrastructure.AssessmentRepository;
import com.syskan.lms.enrollment.infrastructure.EnrollmentRepository;
import com.syskan.lms.enrollment.support.MySqlTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import static org.assertj.core.api.Assertions.assertThat;

/** No outer transaction: checks that each application-service transaction really commits. */
@SpringBootTest
class AssessmentCommitIntegrationTest extends MySqlTestBase {
    private final UUID course = UUID.randomUUID();
    private final UUID learner = UUID.randomUUID();
    private final UUID trainer = UUID.randomUUID();
    @Autowired AssessmentService assessments;
    @Autowired QuestionService questions;
    @Autowired AssessmentSubmissionService submissions;
    @Autowired AssessmentRepository assessmentRepository;
    @Autowired EnrollmentRepository enrollments;
    @Autowired JdbcTemplate jdbc;

    @Test
    void questionEditIncrementsParentVersionAndSubmissionCommits() {
        AssessmentResponse a = assessments.create(course, trainer, new AssessmentRequest("Committed quiz", null, 100));
        long before = assessmentRepository.findById(a.id()).orElseThrow().getVersion();
        UUID yes = UUID.randomUUID(), no = UUID.randomUUID();
        TrainerQuestion q = questions.add(a.id(), trainer, new QuestionRequest(1, "Ready?", QuestionType.SINGLE_CHOICE,
                1, List.of(new Option(yes, "Yes"), new Option(no, "No")), List.of(yes)));
        long after = assessmentRepository.findById(a.id()).orElseThrow().getVersion();
        assertThat(after).isGreaterThan(before);
        assessments.publish(a.id());
        Enrollment e = new Enrollment(learner, course, Instant.now());
        e.confirm(Instant.now());
        enrollments.saveAndFlush(e);
        AttemptResponse attempt = submissions.submit(a.id(), learner,
                new SubmissionRequest(List.of(new AnswerSubmission(q.id(), List.of(yes)))));
        assertThat(attempt.passed()).isTrue();
        assertThat(submissions.getAttempt(attempt.id(), learner).score()).isEqualTo(1);
    }

    @AfterEach
    void removeCommittedFixtures() {
        jdbc.update("DELETE FROM attempts WHERE learner_id = ?", learner.toString());
        jdbc.update("DELETE q FROM questions q JOIN assessments a ON q.assessment_id = a.id WHERE a.course_id = ?",
                course.toString());
        jdbc.update("DELETE FROM assessments WHERE course_id = ?", course.toString());
        jdbc.update("DELETE FROM enrollments WHERE learner_id = ? AND course_id = ?", learner.toString(), course.toString());
    }
}
