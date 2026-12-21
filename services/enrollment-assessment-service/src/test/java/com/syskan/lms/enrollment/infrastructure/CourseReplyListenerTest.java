package com.syskan.lms.enrollment.infrastructure;

import com.syskan.lms.enrollment.application.CourseReplyHandler;
import com.syskan.lms.enrollment.application.CourseReplyProcessor;
import com.syskan.lms.enrollment.application.CourseValidationReply;
import com.syskan.lms.enrollment.application.MessagingEventType;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DeadlockLoserDataAccessException;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class CourseReplyListenerTest {
    private final CourseReplyDecoder decoder = mock(CourseReplyDecoder.class);
    private final CourseReplyProcessor processor = mock(CourseReplyProcessor.class);
    private final CourseReplyHandler handler = mock(CourseReplyHandler.class);
    private final ConsumerRecord<String, String> record =
            new ConsumerRecord<>(CourseReplyDecoder.TOPIC, 1, 3L, "key", "{}");
    private final CourseValidationReply reply = new CourseValidationReply(UUID.randomUUID(),
            MessagingEventType.COURSE_VALIDATED, Instant.now(), "trace", UUID.randomUUID(),
            UUID.randomUUID(), UUID.randomUUID(), null);

    @Test
    void preventsEnablingWithoutRealHandler() {
        assertThatThrownBy(() -> new CourseReplyListener(decoder, processor, Optional.empty(), true))
                .isInstanceOf(IllegalStateException.class);
        var disabled = new CourseReplyListener(decoder, processor, Optional.empty(), false);
        assertThatThrownBy(() -> disabled.onReply(record)).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(decoder, processor);
    }

    @Test
    void handsValidatedMessagesToTransactionAndLetsDeadlocksEscape() {
        var listener = new CourseReplyListener(decoder, processor, Optional.of(handler), true);
        when(decoder.decode(record)).thenReturn(reply);
        doThrow(new DeadlockLoserDataAccessException("deadlock", null))
                .doNothing().when(processor).process(reply, handler);

        assertThatThrownBy(() -> listener.onReply(record)).isInstanceOf(DeadlockLoserDataAccessException.class);
        listener.onReply(record);
        verify(processor, times(2)).process(reply, handler);
    }

    @Test
    void invalidMessagesNeverReachTransaction() {
        var listener = new CourseReplyListener(decoder, processor, Optional.of(handler), true);
        when(decoder.decode(record)).thenThrow(new InvalidMessagingEventException("bad payload"));
        assertThatThrownBy(() -> listener.onReply(record)).isInstanceOf(InvalidMessagingEventException.class);
        verifyNoInteractions(processor, handler);
    }
}
