package com.syskan.lms.enrollment.domain;

import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

class EnrollmentSagaTest {
    @Test
    void onlyValidatingSagaMayBeDecided() {
        UUID learner = UUID.randomUUID(), enrollment = UUID.randomUUID();
        var saga = new EnrollmentSaga(learner, enrollment, Instant.now().plusSeconds(30), "trace");
        assertThat(saga.getStatus()).isEqualTo(SagaStatus.VALIDATING);
        assertThat(saga.getEnrollmentId()).isEqualTo(enrollment);
        saga.complete();
        assertThat(saga.getStatus()).isEqualTo(SagaStatus.COMPLETED);
        assertThatThrownBy(saga::compensate).isInstanceOf(IllegalStateException.class);
        var rejected = new EnrollmentSaga(learner, enrollment, Instant.now().plusSeconds(30), "trace");
        rejected.compensate();
        assertThat(rejected.getStatus()).isEqualTo(SagaStatus.COMPENSATED);
        assertThatThrownBy(rejected::complete).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new EnrollmentSaga(learner, null, Instant.now(), "trace")).isInstanceOf(NullPointerException.class);
    }

    @Test
    void timeoutBoundaryAndTerminalFailureAreExplicit() {
        UUID learner = UUID.randomUUID(), enrollment = UUID.randomUUID();
        Instant deadline = Instant.parse("2026-12-20T12:00:30Z");
        var saga = new EnrollmentSaga(learner, enrollment, deadline, "original-trace");
        assertThat(saga.getDeadlineAt()).isEqualTo(deadline);
        assertThat(saga.getTraceId()).isEqualTo("original-trace");
        assertThat(saga.deadlineReached(deadline.minusNanos(1))).isFalse();
        assertThat(saga.deadlineReached(deadline)).isTrue();
        assertThat(saga.deadlineReached(deadline.plusSeconds(1))).isTrue();
        saga.fail();
        assertThat(saga.getStatus()).isEqualTo(SagaStatus.FAILED);
        assertThatThrownBy(saga::complete).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(saga::fail).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new EnrollmentSaga(learner, enrollment, deadline, " "))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new EnrollmentSaga(learner, enrollment, deadline, "x".repeat(256)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
