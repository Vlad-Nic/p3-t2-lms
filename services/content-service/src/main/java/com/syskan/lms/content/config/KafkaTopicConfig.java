package com.syskan.lms.content.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class KafkaTopicConfig {

    @Bean
    public NewTopic moduleCreatedTopic(KafkaTopicsProperties topics) {
        return new NewTopic(topics.getModuleCreated(), 1, (short) 1);
    }

    @Bean
    public NewTopic lessonAddedTopic(KafkaTopicsProperties topics) {
        return new NewTopic(topics.getLessonAdded(), 1, (short) 1);
    }

    @Bean
    public NewTopic progressUpdatedTopic(KafkaTopicsProperties topics) {
        return new NewTopic(topics.getProgressUpdated(), 1, (short) 1);
    }

    @Bean
    public NewTopic lessonCompletedTopic(KafkaTopicsProperties topics) {
        return new NewTopic(topics.getLessonCompleted(), 1, (short) 1);
    }

    @Bean
    public NewTopic courseCompletedTopic(KafkaTopicsProperties topics) {
        return new NewTopic(topics.getCourseCompleted(), 1, (short) 1);
    }
}