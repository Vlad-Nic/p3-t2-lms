package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.domain.EnrollmentSaga;
import com.syskan.lms.enrollment.domain.SagaStatus;
import com.syskan.lms.enrollment.infrastructure.EnrollmentSagaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class SagaTimeoutWorkerTest {
    private final EnrollmentSagaRepository sagas = mock(EnrollmentSagaRepository.class);
    private final EnrollmentSagaService service = mock(EnrollmentSagaService.class);

    @Test
    void disabledWorkerDoesNotQuery() {
        new SagaTimeoutWorker(sagas, service, false, 20).poll();
        verifyNoInteractions(sagas, service);
    }

    @Test
    void failedCandidateDoesNotPreventNextCandidate() {
        var first = saga();
        var second = saga();
        when(sagas.findByStatusAndDeadlineAtLessThanEqualOrderByDeadlineAtAscIdAsc(
                eq(SagaStatus.VALIDATING), any(Instant.class), eq(PageRequest.of(0, 20))))
                .thenReturn(List.of(first, second));
        doThrow(new IllegalStateException("database busy")).when(service).expire(first.getId());
        new SagaTimeoutWorker(sagas, service, true, 20).poll();
        var ordered = inOrder(service);
        ordered.verify(service).expire(first.getId());
        ordered.verify(service).expire(second.getId());
    }

    @Test
    void interruptedWorkerStopsBeforeMutatingCandidate() {
        when(sagas.findByStatusAndDeadlineAtLessThanEqualOrderByDeadlineAtAscIdAsc(
                eq(SagaStatus.VALIDATING), any(Instant.class), eq(PageRequest.of(0, 20))))
                .thenReturn(List.of(saga()));
        Thread.currentThread().interrupt();
        try {
            new SagaTimeoutWorker(sagas, service, true, 20).poll();
            verifyNoInteractions(service);
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void rejectsInvalidBatchAndTimeoutConfiguration() {
        assertThatThrownBy(() -> new SagaTimeoutWorker(sagas, service, true, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new EnrollmentSagaService(null, sagas, null, null, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private EnrollmentSaga saga() {
        return new EnrollmentSaga(UUID.randomUUID(), UUID.randomUUID(), Instant.now().minusSeconds(1), "trace");
    }
}
