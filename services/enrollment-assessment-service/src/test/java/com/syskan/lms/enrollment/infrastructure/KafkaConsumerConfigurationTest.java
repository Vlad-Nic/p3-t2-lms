package com.syskan.lms.enrollment.infrastructure;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.common.TopicPartition;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.ConsumerRecordRecoverer;
import org.springframework.kafka.listener.MessageListenerContainer;
import org.springframework.dao.DeadlockLoserDataAccessException;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class KafkaConsumerConfigurationTest {
    @SuppressWarnings("unchecked")
    private final KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
    private final KafkaConsumerConfiguration config = new KafkaConsumerConfiguration();

    @Test
    void createsRecordErrorHandlerAndPreservesSourcePartition() {
        var handler = config.kafkaErrorHandler(kafka, 0);
        assertThat(handler.isAckAfterHandle()).isTrue();
        var record = new ConsumerRecord<>(CourseReplyDecoder.TOPIC, 2, 9L, "key", "{}");
        assertThat(KafkaConsumerConfiguration.deadLetterDestination(record, new IllegalStateException()))
                .isEqualTo(new TopicPartition(CourseReplyDecoder.TOPIC + ".DLT", 2));
    }

    @Test
    void deadlockRetriesThreeTimesBeforeRecovery() {
        ConsumerRecordRecoverer recovery = mock(ConsumerRecordRecoverer.class);
        var handler = KafkaConsumerConfiguration.retryHandler(recovery, 0);
        var record = new ConsumerRecord<>(CourseReplyDecoder.TOPIC, 0, 10L, "key", "{}");
        Consumer<?, ?> consumer = mock(Consumer.class);
        MessageListenerContainer container = mock(MessageListenerContainer.class);
        var deadlock = new DeadlockLoserDataAccessException("deadlock", null);
        for (int attempt = 0; attempt < 3; attempt++) {
            assertThat(handler.handleOne(deadlock, record, consumer, container)).isFalse();
        }
        verifyNoInteractions(recovery);
        assertThat(handler.handleOne(deadlock, record, consumer, container)).isTrue();
        verify(recovery).accept(record, deadlock);
    }

    @Test
    void invalidMessageRecoversImmediatelyAndFailedRecoveryIsNotHandled() {
        ConsumerRecordRecoverer recovery = mock(ConsumerRecordRecoverer.class);
        var handler = KafkaConsumerConfiguration.retryHandler(recovery, 0);
        var record = new ConsumerRecord<>(CourseReplyDecoder.TOPIC, 0, 11L, "key", "{}");
        Consumer<?, ?> consumer = mock(Consumer.class);
        MessageListenerContainer container = mock(MessageListenerContainer.class);
        var invalid = new InvalidMessagingEventException("invalid");
        doThrow(new IllegalStateException("DLT unavailable")).doNothing()
                .when(recovery).accept(record, invalid);
        assertThat(handler.handleOne(invalid, record, consumer, container)).isFalse();
        assertThat(handler.handleOne(invalid, record, consumer, container)).isTrue();
        verify(recovery, times(2)).accept(record, invalid);
    }

    @Test
    void rejectsNegativeBackoff() {
        assertThatThrownBy(() -> config.kafkaErrorHandler(kafka, -1))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
