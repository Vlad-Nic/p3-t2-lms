package com.revature.p2.team.lms.enrollment;

import com.revature.p2.team.lms.common.exceptions.ConflictException;
import com.revature.p2.team.lms.common.exceptions.NotFoundException;
import com.revature.p2.team.lms.course.enums.CourseStatus;
import com.revature.p2.team.lms.course.model.Course;
import com.revature.p2.team.lms.course.repository.CourseRepository;
import com.revature.p2.team.lms.enrollment.dto.AnswerSubmissionRequest;
import com.revature.p2.team.lms.enrollment.dto.AssessmentSubmissionRequest;
import com.revature.p2.team.lms.enrollment.enums.EnrollmentStatus;
import com.revature.p2.team.lms.enrollment.service.*;
import com.revature.p2.team.lms.notification.repository.NotificationRepository;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class M4CrossModuleIntegrationTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired CourseRepository courses;
    @Autowired EnrollmentService enrollments;
    @Autowired AssessmentAccessService access;
    @Autowired AssessmentService assessments;
    @Autowired AssessmentSubmissionService submissions;
    @Autowired AssessmentResultService results;
    @Autowired LearnerAttemptService attempts;
    @Autowired NotificationRepository notifications;
    private Long learner, trainer, otherTrainer, admin, courseId;

    private Long user(String name, String role) {
        String email = "m4-cross-" + name + "@example.test";
        jdbc.update("INSERT INTO users (email, password_hash, first_name, last_name) VALUES (?, ?, ?, ?)",
                email, "test-hash", "Test", name);
        Long id = jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
        Long roleId = jdbc.queryForObject("SELECT id FROM roles WHERE name = ?", Long.class, role);
        jdbc.update("INSERT INTO user_roles (user_id, role_id) VALUES (?, ?)", id, roleId);
        return id;
    }

    @BeforeEach void setup() {
        learner = user("learner", "LEARNER");
        trainer = user("trainer", "TRAINER");
        otherTrainer = user("other", "TRAINER");
        admin = user("admin", "ADMIN");
        var course = new Course("M4 test course", "Test fixture");
        course.setTrainerId(trainer);
        course.setStatus(CourseStatus.PUBLISHED);
        courseId = courses.saveAndFlush(course).getId();
    }

    @Test void eligibleLearnerAndOwnerCompleteRealAssessmentWorkflow() {
        access.requireCourseManagementAccess(trainer, courseId);
        assertTrue(access.getTrainerCourses(trainer).stream().anyMatch(c -> c.id().equals(courseId)));
        var enrollment = enrollments.enroll(learner, courseId);
        assertEquals(EnrollmentStatus.ACTIVE, enrollment.getStatus());
        var assessment = assessments.createAssessment(courseId, "Test quiz", "", 70);
        var question = assessments.addQuestion(assessment.getId(), "Choose A", 10, 1);
        var option = assessments.addQuestionOption(question.getId(), "A", true, 1);
        assessments.addQuestionOption(question.getId(), "B", false, 2);
        assessments.publishAssessment(assessment.getId());
        var attempt = submissions.submitAssessment(learner, assessment.getId(), new AssessmentSubmissionRequest(
                List.of(new AnswerSubmissionRequest(question.getId(), option.getId()))));
        assertTrue(attempt.attempt().passed());
        assertEquals(10, attempt.attempt().score());
        assertEquals(courseId, attempt.attempt().courseId());
        assertEquals("Choose A", attempt.answers().getFirst().questionText());
        assertEquals(3, notifications.findAllByRecipientIdAndActiveTrueOrderByCreatedAtDescIdDesc(learner).size());
        assertTrue(results.getAdminAssessments(admin).stream().anyMatch(a -> a.id().equals(assessment.getId())));
        assertEquals(1, results.getAssessmentResults(trainer, assessment.getId()).size());
        assessments.closeAssessment(assessment.getId());
        assertEquals(1, attempts.getLearnerAttempts(learner).size());
    }

    @Test void unassignedTrainerIsDenied() {
        assertThrows(AccessDeniedException.class, () -> access.requireCourseManagementAccess(otherTrainer, courseId));
    }

    @Test void missingCourseCannotCreateEnrollment() {
        assertThrows(NotFoundException.class, () -> enrollments.enroll(learner, Long.MAX_VALUE));
    }

    @Test void unpublishedCourseCannotCreateEnrollment() {
        var draft = courses.saveAndFlush(new Course("Draft", "Test fixture"));
        assertThrows(ConflictException.class, () -> enrollments.enroll(learner, draft.getId()));
        assertTrue(notifications.findAllByRecipientIdAndActiveTrueOrderByCreatedAtDescIdDesc(learner).isEmpty());
    }
    @Test void retakesAndCancelledEnrollmentPreserveAuthorizedNamedResults() {
        Long otherLearner = user("other-learner", "LEARNER");
        var enrollment = enrollments.enroll(learner, courseId);
        var assessment = assessments.createAssessment(courseId, "History quiz", "", 70);
        var question = assessments.addQuestion(assessment.getId(), "Choose A", 10, 1);
        var correct = assessments.addQuestionOption(question.getId(), "A", true, 1);
        var incorrect = assessments.addQuestionOption(question.getId(), "B", false, 2);
        assessments.publishAssessment(assessment.getId());
        var failed = submissions.submitAssessment(learner, assessment.getId(), new AssessmentSubmissionRequest(
                List.of(new AnswerSubmissionRequest(question.getId(), incorrect.getId()))));
        var passed = submissions.submitAssessment(learner, assessment.getId(), new AssessmentSubmissionRequest(
                List.of(new AnswerSubmissionRequest(question.getId(), correct.getId()))));
        assertFalse(failed.attempt().passed());
        assertEquals(0, failed.attempt().score());
        assertTrue(passed.attempt().passed());
        assertEquals(10, passed.attempt().score());
        assertNotEquals(failed.attempt().id(), passed.attempt().id());
        var trainerResults = results.getAssessmentResults(trainer, assessment.getId());
        assertEquals(2, trainerResults.size());
        assertTrue(trainerResults.stream().allMatch(a -> "Test learner".equals(a.learnerName())));
        assertEquals(2, results.getAssessmentResults(admin, assessment.getId()).size());
        assertEquals(10, results.getAttemptDetails(admin, passed.attempt().id()).attempt().score());
        // Denied read operations should be last in the transaction: Spring may mark it rollback-only.
        assessments.closeAssessment(assessment.getId());
        enrollments.softDeleteEnrollment(enrollment.getId(), learner);
        assertEquals(2, attempts.getLearnerAttempts(learner).size());
        assertEquals("Choose A", attempts.getAttemptDetails(learner, passed.attempt().id()).answers().getFirst().questionText());
        assertEquals(4, notifications.findAllByRecipientIdAndActiveTrueOrderByCreatedAtDescIdDesc(learner).size());
        assertTrue(notifications.findAllByRecipientIdAndActiveTrueOrderByCreatedAtDescIdDesc(otherLearner).isEmpty());
        assertThrows(AccessDeniedException.class, () -> results.getAssessmentResults(otherTrainer, assessment.getId()));
        assertThrows(AccessDeniedException.class, () -> attempts.getAttemptDetails(otherLearner, passed.attempt().id()));
    }
}
