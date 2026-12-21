package com.syskan.lms.review.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.syskan.lms.review.domain.OutboxStatus;
import com.syskan.lms.review.infrastructure.OutboxRepository;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OutboxRelayTest {

    private final OutboxRepository outbox = mock(OutboxRepository.class);
    private final OutboxPublication publication = mock(OutboxPublication.class);

    @Test
    void disabledRelayDoesNothing() {
        assertThat(new OutboxRelay(outbox, publication, false, 10).poll()).isZero();
        verifyNoInteractions(outbox, publication);
    }

    @Test
    void publishesEachDueRowAndKeepsGoingAfterAFailure() {
        UUID sent = UUID.randomUUID(), skipped = UUID.randomUUID(), broken = UUID.randomUUID(), last = UUID.randomUUID();
        when(outbox.findDueIds(eq(OutboxStatus.NEW), any(), any())).thenReturn(List.of(sent, skipped, broken, last));
        when(publication.publish(sent)).thenReturn(true);
        when(publication.publish(skipped)).thenReturn(false);
        when(publication.publish(broken)).thenThrow(new IllegalStateException("db down"));
        when(publication.publish(last)).thenReturn(true);

        assertThat(new OutboxRelay(outbox, publication, true, 10).poll()).isEqualTo(2);
        verify(publication).publish(last);
    }
}
