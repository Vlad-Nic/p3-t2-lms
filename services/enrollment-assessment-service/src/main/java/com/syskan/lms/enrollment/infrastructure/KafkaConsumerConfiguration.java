package com.syskan.lms.enrollment.infrastructure;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.TopicPartition;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.listener.ConsumerRecordRecoverer;
import org.springframework.util.backoff.FixedBackOff;

import java.time.Duration;

@Configuration
public class KafkaConsumerConfiguration {
    @Bean
    public DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> kafka,
                                                 @Value("${lms.messaging.retry-delay-ms}") long delayMs) {
        if (delayMs < 0) {
            throw new IllegalArgumentException("Consumer retry delay must not be negative");
        }
        var recoverer = new DeadLetterPublishingRecoverer(kafka, KafkaConsumerConfiguration::deadLetterDestination);
        // Keep the source record unacknowledged if publishing its DLT copy fails.
        recoverer.setFailIfSendResultIsError(true);
        recoverer.setWaitForSendResultTimeout(Duration.ofSeconds(15));
        recoverer.setVerifyPartition(false); // DLT must be provisioned with matching partitions.

        return retryHandler(recoverer, delayMs);
    }

    static DefaultErrorHandler retryHandler(ConsumerRecordRecoverer recoverer, long delayMs) {
        // One initial delivery plus three retries, including translated MySQL deadlocks.
        var errors = new DefaultErrorHandler(recoverer, new FixedBackOff(delayMs, 3));
        errors.addRetryableExceptions(PessimisticLockingFailureException.class);
        errors.addNotRetryableExceptions(InvalidMessagingEventException.class);
        errors.setResetStateOnExceptionChange(false);
        errors.setAckAfterHandle(true);
        return errors;
    }

    static TopicPartition deadLetterDestination(ConsumerRecord<?, ?> record, Exception failure) {
        return new TopicPartition(record.topic() + ".DLT", record.partition());
    }
}
