package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.domain.EnrollmentSaga;
import com.syskan.lms.enrollment.domain.SagaStatus;
import com.syskan.lms.enrollment.infrastructure.EnrollmentSagaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
public class SagaTimeoutWorker {
    private static final Logger log = LoggerFactory.getLogger(SagaTimeoutWorker.class);
    private final EnrollmentSagaRepository sagas;
    private final EnrollmentSagaService service;
    private final boolean enabled;
    private final int batchSize;

    public SagaTimeoutWorker(EnrollmentSagaRepository sagas, EnrollmentSagaService service,
                             @Value("${lms.saga.timeout-enabled}") boolean enabled,
                             @Value("${lms.saga.timeout-batch-size}") int batchSize) {
        if (batchSize < 1) {
            throw new IllegalArgumentException("Saga timeout batch size must be positive");
        }
        this.sagas = sagas;
        this.service = service;
        this.enabled = enabled;
        this.batchSize = batchSize;
    }

    // No outer transaction: one failing candidate must not roll back other expirations.
    @Scheduled(fixedDelayString = "${lms.saga.timeout-poll-delay-ms}")
    public void poll() {
        if (!enabled) {
            return;
        }
        var candidates = sagas.findByStatusAndDeadlineAtLessThanEqualOrderByDeadlineAtAscIdAsc(
                SagaStatus.VALIDATING, Instant.now(), PageRequest.of(0, batchSize));
        for (EnrollmentSaga saga : candidates) {
            if (Thread.currentThread().isInterrupted()) {
                return;
            }
            try {
                service.expire(saga.getId());
            } catch (RuntimeException ex) {
                log.warn("Saga timeout transaction failed; will retry: sagaId={}, error={}",
                        saga.getId(), ex.getClass().getSimpleName());
            }
        }
    }
}
