package com.syskan.lms.enrollment.infrastructure;

import com.syskan.lms.enrollment.domain.*;
import com.syskan.lms.enrollment.support.MySqlTestBase;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class Module4RepositoryTest extends MySqlTestBase {

        private static final Instant TIME = Instant.parse("2026-12-17T12:00:00.123456Z");
        private static final Instant LATER = TIME.plusSeconds(60);
        private static final String OPTIONS = "[{\"id\":\"a\",\"text\":\"Correct\"},{\"id\":\"b\",\"text\":\"Wrong\"}]";
        private static final String CORRECT = "[\"a\"]";
        private static final String ANSWERS = "[{\"questionId\":\"q\",\"selectedOptionIds\":[\"a\"],\"awardedPoints\":2}]";

        @Autowired
        EnrollmentRepository enrollments;
        @Autowired
        AssessmentRepository assessments;
        @Autowired
        QuestionRepository questions;
        @Autowired
        AssessmentAttemptRepository attempts;
        @Autowired
        EntityManager em;
        @Autowired
        JdbcTemplate jdbc;

        @Test
        void enrollmentRoundTripAndQueries() {
                UUID learner = UUID.randomUUID(), course = UUID.randomUUID();
                Enrollment saved = enrollments.saveAndFlush(new Enrollment(learner, course, TIME));
                UUID id = saved.getId();
                clearCache();

                Enrollment found = enrollments.findById(id).orElseThrow();
                assertThat(found.getId()).isEqualTo(id);
                assertThat(found.getLearnerId()).isEqualTo(learner);
                assertThat(found.getCourseId()).isEqualTo(course);
                assertThat(found.getStatus()).isEqualTo(EnrollmentStatus.PENDING);
                assertThat(found.getRequestedAt()).isEqualTo(TIME);
                assertThat(found.getDecidedAt()).isNull();
                assertThat(found.getRejectionReason()).isNull();
                assertThat(found.getCreatedBy()).isEqualTo(learner.toString());
                assertThat(found.getCreatedAt()).isNotNull();
                assertThat(found.getCreatedAt().getNano() % 1000).isZero();
                assertThat(found.getUpdatedAt()).isEqualTo(found.getCreatedAt());
                assertThat(found.getVersion()).isZero();
                assertThat(jdbc.queryForObject("SELECT id FROM enrollments WHERE id = ?", String.class, id.toString()))
                                .isEqualTo(id.toString());
                found.confirm(LATER);
                enrollments.saveAndFlush(found);
                clearCache();

                Enrollment confirmed = enrollments.findByIdAndLearnerId(id, learner).orElseThrow();
                assertThat(confirmed.getStatus()).isEqualTo(EnrollmentStatus.CONFIRMED);
                assertThat(confirmed.getDecidedAt()).isEqualTo(LATER);
                assertThat(confirmed.getVersion()).isEqualTo(1L);
                assertThat(confirmed.getUpdatedAt()).isAfterOrEqualTo(confirmed.getCreatedAt());
                assertThat(enrollments.findByIdAndLearnerId(id, UUID.randomUUID())).isEmpty();
                assertThat(enrollments.findByLearnerIdOrderByRequestedAtDesc(learner)).hasSize(1);
                assertThat(enrollments.findByLearnerIdAndCourseIdAndStatusIn(
                                learner, course, Set.of(EnrollmentStatus.CONFIRMED))).isPresent();
                assertThat(enrollments.existsByLearnerIdAndCourseIdAndStatusIn(
                                learner, course, Set.of(EnrollmentStatus.PENDING))).isFalse();
                assertThat(enrollments.existsByLearnerIdAndCourseIdAndStatusIn(
                                learner, course, Set.of(EnrollmentStatus.CONFIRMED))).isTrue();
        }

        @Test
        void rejectedEnrollmentCanBeRetried() {
                UUID learner = UUID.randomUUID(), course = UUID.randomUUID();
                Enrollment rejected = new Enrollment(learner, course, TIME);
                rejected.reject("COURSE_NOT_PUBLISHED", LATER);
                enrollments.saveAndFlush(rejected);
                Enrollment retry = enrollments.saveAndFlush(new Enrollment(learner, course, LATER));
                clearCache();
                Enrollment found = enrollments.findById(rejected.getId()).orElseThrow();
                assertThat(found.getStatus()).isEqualTo(EnrollmentStatus.REJECTED);
                assertThat(found.getRejectionReason()).isEqualTo("COURSE_NOT_PUBLISHED");
                assertThat(found.getDecidedAt()).isEqualTo(LATER);
                assertThat(enrollments.findByLearnerIdAndCourseIdAndStatusIn(
                                learner, course, Set.of(EnrollmentStatus.PENDING, EnrollmentStatus.CONFIRMED)))
                                .get().extracting(Enrollment::getId).isEqualTo(retry.getId());
        }

        @Test
        void assessmentRoundTripAndQueries() {
                UUID course = UUID.randomUUID(), trainer = UUID.randomUUID();
                Assessment saved = assessments.saveAndFlush(new Assessment(course, "Java", trainer));
                saved.updateDetails("Java basics", "Chapter one", 85);
                assessments.saveAndFlush(saved);
                assessments.saveAndFlush(new Assessment(UUID.randomUUID(), "Other course", trainer));
                clearCache();
                Assessment found = assessments.findById(saved.getId()).orElseThrow();
                assertThat(found.getCourseId()).isEqualTo(course);
                assertThat(found.getTitle()).isEqualTo("Java basics");
                assertThat(found.getDescription()).isEqualTo("Chapter one");
                assertThat(found.getPassMark()).isEqualTo(85);
                assertThat(found.getStatus()).isEqualTo(AssessmentStatus.DRAFT);
                assertThat(found.isActive()).isTrue();
                assertThat(found.getCreatedBy()).isEqualTo(trainer.toString());
                assertThat(assessments.findByIdAndActiveTrue(found.getId())).isPresent();
                assertThat(assessments.findByCourseIdAndActiveTrueOrderByCreatedAtDesc(course)).hasSize(1);
                assertThat(assessments.findByCourseIdAndStatusAndActiveTrue(course, AssessmentStatus.PUBLISHED))
                                .isEmpty();
        }

        @Test
        void questionsRoundTripWithNativeJsonAndOrdering() {
                UUID trainer = UUID.randomUUID();
                Assessment assessment = assessments.saveAndFlush(new Assessment(UUID.randomUUID(), "Quiz", trainer));
                Question second = questions.saveAndFlush(new Question(assessment.getId(), 2, "Second?",
                                QuestionType.SINGLE_CHOICE, OPTIONS, CORRECT, QuestionSource.AI_DRAFT, 2, trainer));
                Question first = questions.saveAndFlush(new Question(assessment.getId(), 1, "First?",
                                QuestionType.SINGLE_CHOICE, OPTIONS, CORRECT, QuestionSource.MANUAL, 1, trainer));
                clearCache();
                var ordered = questions.findByAssessmentIdAndActiveTrueOrderByPositionAsc(assessment.getId());
                assertThat(ordered).extracting(Question::getId).containsExactly(first.getId(), second.getId());
                Question found = ordered.get(1);
                assertThat(found.getAssessmentId()).isEqualTo(assessment.getId());
                assertThat(found.getPosition()).isEqualTo(2);
                assertThat(found.getPrompt()).isEqualTo("Second?");
                assertThat(found.getType()).isEqualTo(QuestionType.SINGLE_CHOICE);
                assertThat(found.getOptions()).contains("Correct", "Wrong");
                assertThat(found.getCorrectAnswers()).contains("a");
                assertThat(found.getSource()).isEqualTo(QuestionSource.AI_DRAFT);
                assertThat(found.getStatus()).isEqualTo(QuestionStatus.DRAFT);
                assertThat(found.getPoints()).isEqualTo(2);
                assertThat(found.isActive()).isTrue();
                assertThat(ordered.getFirst().getStatus()).isEqualTo(QuestionStatus.APPROVED);
                assertThat(questions.findByIdAndActiveTrue(first.getId())).isPresent();
                assertThat(jdbc.queryForObject("SELECT JSON_TYPE(options) FROM questions WHERE id = ?",
                                String.class, second.getId().toString())).isEqualTo("ARRAY");
                assertThat(jdbc.queryForObject("SELECT JSON_LENGTH(options) FROM questions WHERE id = ?",
                                Integer.class, second.getId().toString())).isEqualTo(2);
                assertThat(jdbc.queryForObject(
                                "SELECT JSON_UNQUOTE(JSON_EXTRACT(correct_answers, '$[0]')) FROM questions WHERE id = ?",
                                String.class, second.getId().toString())).isEqualTo("a");
        }

        @Test
        void attemptsRoundTripAndKeepEverySubmission() {
                UUID learner = UUID.randomUUID(), course = UUID.randomUUID();
                Enrollment enrollment = new Enrollment(learner, course, TIME);
                enrollment.confirm(TIME);
                enrollments.saveAndFlush(enrollment);
                Assessment assessment = assessments.saveAndFlush(new Assessment(course, "Quiz", UUID.randomUUID()));
                AssessmentAttempt first = attempts.saveAndFlush(
                                new AssessmentAttempt(
                                                assessment.getId(),
                                                enrollment.getId(),
                                                learner,
                                                1,
                                                2,
                                                assessment.getPassMark(),
                                                ANSWERS,
                                                TIME));

                AssessmentAttempt second = attempts.saveAndFlush(
                                new AssessmentAttempt(
                                                assessment.getId(),
                                                enrollment.getId(),
                                                learner,
                                                2,
                                                2,
                                                assessment.getPassMark(),
                                                ANSWERS,
                                                LATER));
                clearCache();
                AssessmentAttempt failedAttempt = attempts.findById(first.getId()).orElseThrow();
                assertThat(failedAttempt.isPassed()).isFalse();
                AssessmentAttempt found = attempts.findById(second.getId()).orElseThrow();
                assertThat(found.getAssessmentId()).isEqualTo(assessment.getId());
                assertThat(found.getEnrollmentId()).isEqualTo(enrollment.getId());
                assertThat(found.getLearnerId()).isEqualTo(learner);
                assertThat(found.getScore()).isEqualTo(2);
                assertThat(found.getMaxScore()).isEqualTo(2);
                assertThat(found.isPassed()).isTrue();
                assertThat(found.getAnswers()).contains("awardedPoints");
                assertThat(found.getSubmittedAt()).isEqualTo(LATER);
                assertThat(attempts.findByLearnerIdOrderBySubmittedAtDesc(learner))
                                .extracting(AssessmentAttempt::getId).containsExactly(second.getId(), first.getId());
                assertThat(attempts.findByAssessmentIdOrderBySubmittedAtDesc(assessment.getId())).hasSize(2);
                assertThat(attempts.findByIdAndLearnerId(first.getId(), learner)).isPresent();
                assertThat(attempts.findByEnrollmentIdOrderBySubmittedAtDesc(enrollment.getId())).hasSize(2);
                assertThat(jdbc.queryForObject("SELECT JSON_TYPE(answers) FROM attempts WHERE id = ?",
                                String.class, found.getId().toString())).isEqualTo("ARRAY");
        }

        @Test
        void staleVersionCannotOverwriteNewerAssessment() {
                Assessment assessment = assessments
                                .saveAndFlush(new Assessment(UUID.randomUUID(), "Original", UUID.randomUUID()));
                jdbc.update("UPDATE assessments SET title = 'Other update', version = version + 1 WHERE id = ?",
                                assessment.getId().toString());
                assessment.updateDetails("My update", null, 70);
                assertThatThrownBy(() -> assessments.saveAndFlush(assessment))
                                .isInstanceOf(ObjectOptimisticLockingFailureException.class);
        }

        private void clearCache() {
                em.flush();
                em.clear();
        }
}
