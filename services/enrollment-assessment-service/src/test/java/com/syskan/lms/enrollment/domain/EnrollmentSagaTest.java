package com.syskan.lms.enrollment.domain;

import org.junit.jupiter.api.Test;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

class EnrollmentSagaTest {
    @Test
    void onlyValidatingSagaMayBeDecided() {
        UUID learner = UUID.randomUUID(), enrollment = UUID.randomUUID();
        var saga = new EnrollmentSaga(learner, enrollment);
        assertThat(saga.getStatus()).isEqualTo(SagaStatus.VALIDATING);
        assertThat(saga.getEnrollmentId()).isEqualTo(enrollment);
        saga.complete();
        assertThat(saga.getStatus()).isEqualTo(SagaStatus.COMPLETED);
        assertThatThrownBy(saga::compensate).isInstanceOf(IllegalStateException.class);
        var rejected = new EnrollmentSaga(learner, enrollment);
        rejected.compensate();
        assertThat(rejected.getStatus()).isEqualTo(SagaStatus.COMPENSATED);
        assertThatThrownBy(rejected::complete).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new EnrollmentSaga(learner, null)).isInstanceOf(NullPointerException.class);
    }
}
