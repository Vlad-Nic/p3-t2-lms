package com.syskan.lms.enrollment.domain;

import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;

class DomainRulesTest {
    private final UUID learner = UUID.randomUUID();
    private final UUID course = UUID.randomUUID();
    private final Instant now = Instant.parse("2026-12-17T12:00:00.123456789Z");

    @Test
    void enrollmentStartsPendingAndOnlyDecidesOnce() {
        Enrollment enrollment = new Enrollment(learner, course, now);
        assertThat(enrollment.getRequestedAt()).isEqualTo(Instant.parse("2026-12-17T12:00:00.123456Z"));
        enrollment.confirm(now);
        assertThat(enrollment.getStatus()).isEqualTo(EnrollmentStatus.CONFIRMED);
        assertThatThrownBy(() -> enrollment.confirm(now)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> enrollment.reject("REJECTED", now)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectedEnrollmentCannotBeDecidedAgain() {
        Enrollment enrollment = new Enrollment(learner, course, now);
        enrollment.reject("COURSE_NOT_PUBLISHED", now);
        assertThat(enrollment.getStatus()).isEqualTo(EnrollmentStatus.REJECTED);
        assertThatThrownBy(() -> enrollment.confirm(now)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void assessmentEnforcesPassMarkRangeAndDefaults() {
        Assessment assessment = new Assessment(course, "Quiz", learner);
        assertThat(assessment.getPassMark()).isEqualTo(70);
        assertThatThrownBy(() -> assessment.updateDetails("Quiz", null, -1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> assessment.updateDetails("Quiz", null, 101)).isInstanceOf(IllegalArgumentException.class);
        assessment.updateDetails("Quiz", null, 0);
        assertThat(assessment.getPassMark()).isZero();
        assessment.updateDetails("Quiz", "Notes", 100);
        assertThat(assessment.getPassMark()).isEqualTo(100);
    }

    @Test
    void questionEnforcesPositivePositionAndPoints() {
        assertThatThrownBy(() -> question(0, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> question(1, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThat(question(1, 1).getPoints()).isEqualTo(1);
    }

    @Test
    void attemptEnforcesValidScoringRange() {
        assertThatThrownBy(() -> attempt(0, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> attempt(-1, 2)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> attempt(3, 2)).isInstanceOf(IllegalArgumentException.class);
        assertThat(attempt(0, 2).getScore()).isZero();
        assertThat(attempt(2, 2).getScore()).isEqualTo(2);
    }

    private Question question(int position, int points) {
        return new Question(UUID.randomUUID(), position, "Prompt", QuestionType.SINGLE_CHOICE,
                "[]", "[]", QuestionSource.MANUAL, points, learner);
    }

    private AssessmentAttempt attempt(int score, int maxScore) {
        return new AssessmentAttempt(UUID.randomUUID(), UUID.randomUUID(), learner,
                score, maxScore, false, "[]", now);
    }
}
