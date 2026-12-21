package com.syskan.lms.notification.config;

import com.syskan.lms.notification.messaging.InvalidEventException;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.TopicPartition;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
public class KafkaConsumerConfig {

    static final long RETRIES = 3;

    @Bean
    DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> kafka,
            @Value("${lms.messaging.retry-delay-ms}") long retryDelayMs) {
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(kafka,
                KafkaConsumerConfig::deadLetterTopic);
        DefaultErrorHandler handler = new DefaultErrorHandler(recoverer, new FixedBackOff(retryDelayMs, RETRIES));
        handler.addNotRetryableExceptions(InvalidEventException.class);
        return handler;
    }

    static TopicPartition deadLetterTopic(ConsumerRecord<?, ?> record, Exception failure) {
        return new TopicPartition(record.topic() + ".DLT", record.partition());
    }
}
