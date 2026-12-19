package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.domain.OutboxEvent;
import com.syskan.lms.enrollment.domain.OutboxStatus;
import com.syskan.lms.enrollment.infrastructure.OutboxRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class OutboxPublisherTest {
    private final OutboxRepository outbox = mock(OutboxRepository.class);
    private final OutboxPublicationService publication = mock(OutboxPublicationService.class);

    @Test
    void disabledPollDoesNotQueryOrPublish() {
        new OutboxPublisher(outbox, publication, false, 5).poll();
        verifyNoInteractions(outbox, publication);
    }

    @Test
    void pollContinuesAfterOneTransactionFails() {
        OutboxEvent first = event(), second = event();
        when(outbox.findByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAtAscCreatedAtAscIdAsc(
                eq(OutboxStatus.NEW), any(Instant.class), eq(PageRequest.of(0, 5))))
                .thenReturn(List.of(first, second));
        doThrow(new IllegalStateException("database unavailable")).when(publication).publish(first.getId());

        new OutboxPublisher(outbox, publication, true, 5).poll();

        var order = inOrder(publication);
        order.verify(publication).publish(first.getId());
        order.verify(publication).publish(second.getId());
    }

    @Test
    void interruptedPollStopsBeforePublication() {
        OutboxEvent first = event();
        when(outbox.findByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAtAscCreatedAtAscIdAsc(
                eq(OutboxStatus.NEW), any(Instant.class), eq(PageRequest.of(0, 5))))
                .thenReturn(List.of(first));
        Thread.currentThread().interrupt();
        try {
            new OutboxPublisher(outbox, publication, true, 5).poll();
            verifyNoInteractions(publication);
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void rejectsInvalidBatchSize() {
        assertThatThrownBy(() -> new OutboxPublisher(outbox, publication, true, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private OutboxEvent event() {
        return new OutboxEvent(UUID.randomUUID(), UUID.randomUUID(), "ENROLLMENT",
                UUID.randomUUID(), "EnrollmentRequested", "lms.enrollment.events",
                UUID.randomUUID(), "{}", Instant.now());
    }
}
