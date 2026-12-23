package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.common.ApiException;
import com.syskan.lms.enrollment.domain.Enrollment;
import com.syskan.lms.enrollment.infrastructure.EnrollmentRepository;
import com.syskan.lms.enrollment.infrastructure.EnrollmentSagaRepository;
import java.util.UUID;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class EnrollmentSagaConstraintTest {
    @Test
    void onlyLiveSlotViolationsAreClassifiedAsDuplicateEnrollment() {
        var constraint = mock(ConstraintViolationException.class);
        var failure = new DataIntegrityViolationException("constraint", constraint);
        for (String name : new String[]{"uk_enrollments_live", "enrollments.uk_enrollments_live"}) {
            when(constraint.getConstraintName()).thenReturn(name);
            assertThat(EnrollmentSagaService.isLiveSlotViolation(failure)).isTrue();
        }
        for (String name : new String[]{"pk_enrollments", null}) {
            when(constraint.getConstraintName()).thenReturn(name);
            assertThat(EnrollmentSagaService.isLiveSlotViolation(failure)).isFalse();
        }
        assertThat(EnrollmentSagaService.isLiveSlotViolation(new DataIntegrityViolationException("other"))).isFalse();
    }

    @Test
    void translatesRaceButDoesNotSwallowUnrelatedDatabaseFailure() {
        var enrollments = mock(EnrollmentRepository.class);
        var sagas = mock(EnrollmentSagaRepository.class);
        var writer = mock(OutboxWriter.class);
        var service = new EnrollmentSagaService(enrollments, sagas, writer,
                mock(com.syskan.lms.enrollment.infrastructure.CourseEnrollmentGate.class), 30000);
        UUID learner = UUID.randomUUID(), course = UUID.randomUUID();
        var constraint = mock(ConstraintViolationException.class);
        var failure = new DataIntegrityViolationException("constraint", constraint);
        when(enrollments.saveAndFlush(any(Enrollment.class))).thenThrow(failure);
        when(constraint.getConstraintName()).thenReturn("enrollments.uk_enrollments_live");
        assertThatThrownBy(() -> service.request(learner, course, "trace"))
                .isInstanceOfSatisfying(ApiException.class,
                        e -> assertThat(e.getCode()).isEqualTo("DUPLICATE_ENROLLMENT"));
        when(constraint.getConstraintName()).thenReturn("pk_enrollments");
        assertThatThrownBy(() -> service.request(learner, course, "trace")).isSameAs(failure);
        verifyNoInteractions(sagas, writer);
    }
}
