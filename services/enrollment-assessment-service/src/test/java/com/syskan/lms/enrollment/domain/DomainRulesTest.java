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
    void completionRequiresConfirmationAndRetainsOriginalDecision() {
        Enrollment e = new Enrollment(learner, course, now);
        assertThatThrownBy(() -> e.complete(now)).isInstanceOf(IllegalStateException.class);
        e.confirm(now);
        assertThatThrownBy(() -> e.complete(null)).isInstanceOf(NullPointerException.class);
        Instant completion = now.plusSeconds(10);
        e.complete(completion);
        assertThat(e.getStatus()).isEqualTo(EnrollmentStatus.COMPLETED);
        assertThat(e.getCompletedAt()).isEqualTo(Instant.parse("2026-12-17T12:00:10.123456Z"));
        assertThat(e.getDecidedAt()).isEqualTo(Instant.parse("2026-12-17T12:00:00.123456Z"));
        assertThatThrownBy(() -> e.complete(completion)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void assessmentEnforcesPassMarkRangeAndDefaults() {
        Assessment assessment = new Assessment(course, "Quiz", learner);
        assertThat(assessment.getPassMark()).isEqualTo(70);
        assertThatThrownBy(() -> assessment.updateDetails("Quiz", null, -1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> assessment.updateDetails("Quiz", null, 101))
                .isInstanceOf(IllegalArgumentException.class);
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
        return attempt(score, maxScore, 70);
    }

    private AssessmentAttempt attempt(
            int score, int maxScore, int passMark) {

        return new AssessmentAttempt(
                UUID.randomUUID(),
                UUID.randomUUID(),
                learner,
                score,
                maxScore,
                passMark,
                "[]",
                now);
    }

    @Test
    void attemptCalculatesPassingResult() {
        assertThat(attempt(7, 10, 70).isPassed()).isTrue();
        assertThat(attempt(8, 10, 70).isPassed()).isTrue();
        assertThat(attempt(6, 10, 70).isPassed()).isFalse();
    }

    @Test
    void attemptRejectsInvalidPassMark() {
        assertThatThrownBy(() -> attempt(5, 10, -1))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> attempt(5, 10, 101))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void attemptSupportsPassMarkBoundaries() {
        assertThat(attempt(0, 10, 0).isPassed()).isTrue();
        assertThat(attempt(9, 10, 100).isPassed()).isFalse();
        assertThat(attempt(10, 10, 100).isPassed()).isTrue();
    }

    @Test
    void attemptCalculatesPassWithoutRounding() {
        assertThat(attempt(2, 3, 66).isPassed()).isTrue();
        assertThat(attempt(2, 3, 67).isPassed()).isFalse();
    }

    @Test
    void attemptCalculatesPassWithoutOverflow() {
        assertThat(attempt(
                Integer.MAX_VALUE,
                Integer.MAX_VALUE,
                100).isPassed()).isTrue();
    }
}
