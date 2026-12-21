package com.syskan.lms.notification.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.syskan.lms.notification.domain.Notification;
import com.syskan.lms.notification.domain.NotificationType;
import com.syskan.lms.notification.infrastructure.NotificationRepository;
import com.syskan.lms.notification.support.KafkaTestBase;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Pageable;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.MessageListenerContainer;
import org.springframework.test.annotation.DirtiesContext;

@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NotificationKafkaIntegrationTest extends KafkaTestBase {

    private static final Duration TIMEOUT = Duration.ofSeconds(45);
    private static final List<String> TOPICS = List.of(EventEnvelopeDecoder.ENROLLMENT_EVENTS,
            EventEnvelopeDecoder.ASSESSMENT_EVENTS, EventEnvelopeDecoder.COURSE_EVENTS, EventEnvelopeDecoder.REVIEW_EVENTS);

    @Autowired KafkaTemplate<String, String> kafka;
    @Autowired KafkaListenerEndpointRegistry registry;
    @Autowired NotificationRepository notifications;
    @Autowired CourseDirectory courses;

    private MessageListenerContainer listener;

    @BeforeAll
    void createTopicsAndStartListener() throws Exception {
        createTopics(TOPICS.stream().flatMap(t -> java.util.stream.Stream.of(t, t + ".DLT")).toArray(String[]::new));
        listener = registry.getListenerContainer(NotificationEventListener.LISTENER_ID);
        assertThat(listener.isRunning()).isFalse();
        listener.start();
        await().atMost(TIMEOUT).until(() -> {
            var assigned = listener.getAssignedPartitions();
            return assigned != null && assigned.size() == TOPICS.size() * 3;
        });
    }

    @AfterAll
    void stopListener() {
        listener.stop();
    }

    @Test
    void eventsFromEveryTopicBecomeNotifications() throws Exception {
        UUID trainer = UUID.randomUUID(), course = UUID.randomUUID(), learner = UUID.randomUUID();

        send(EventEnvelopeDecoder.COURSE_EVENTS, course, "CoursePublished",
                Map.of("courseId", course, "trainerId", trainer, "title", "Kafka Basics"));
        await().atMost(TIMEOUT).until(() -> courses.findCourse(course).isPresent());
        send(EventEnvelopeDecoder.ENROLLMENT_EVENTS, learner, "EnrollmentConfirmed",
                Map.of("enrollmentId", UUID.randomUUID(), "learnerId", learner, "courseId", course));
        send(EventEnvelopeDecoder.ASSESSMENT_EVENTS, learner, "AssessmentGraded",
                Map.of("learnerId", learner, "courseId", course, "score", 90, "passed", true));
        send(EventEnvelopeDecoder.REVIEW_EVENTS, course, "ReviewCreated",
                Map.of("courseId", course, "reviewId", UUID.randomUUID(), "rating", 5));

        await().atMost(TIMEOUT).until(() -> mine(learner).size() == 2 && mine(trainer).size() == 1);
        assertThat(mine(learner)).extracting(Notification::getType)
                .containsExactlyInAnyOrder(NotificationType.ENROLLMENT_CONFIRMED, NotificationType.ASSESSMENT_GRADED);
        assertThat(mine(trainer).get(0).getBody()).isEqualTo("A learner reviewed \"Kafka Basics\" and rated it 5/5.");

        send(EventEnvelopeDecoder.COURSE_EVENTS, course, "CourseArchived",
                Map.of("courseId", course, "trainerId", trainer, "title", "Kafka Basics"));
        await().atMost(TIMEOUT).until(() -> mine(learner).size() == 3 && mine(trainer).size() == 2);
    }

    @Test
    void redeliveredEventIsNotifiedOnce() throws Exception {
        UUID learner = UUID.randomUUID(), eventId = UUID.randomUUID();
        String event = Events.envelope(eventId, "EnrollmentRejected",
                Map.of("learnerId", learner, "courseId", UUID.randomUUID(), "reason", "FULL"));

        kafka.send(EventEnvelopeDecoder.ENROLLMENT_EVENTS, learner.toString(), event).get(10, TimeUnit.SECONDS);
        kafka.send(EventEnvelopeDecoder.ENROLLMENT_EVENTS, learner.toString(), event).get(10, TimeUnit.SECONDS);

        await().atMost(TIMEOUT).until(() -> mine(learner).size() == 1);
        Thread.sleep(2000);
        assertThat(mine(learner)).hasSize(1);
    }

    @Test
    void invalidEventGoesToTheTopicsDeadLetterTopic() throws Exception {
        UUID course = UUID.randomUUID();
        String bad = Events.envelope(UUID.randomUUID(), "ReviewCreated", Map.of("courseId", course))
                .replace("\"schemaVersion\":1", "\"schemaVersion\":9");

        kafka.send(EventEnvelopeDecoder.REVIEW_EVENTS, course.toString(), bad).get(10, TimeUnit.SECONDS);

        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, "dlt-reader-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class))) {
            consumer.subscribe(List.of(EventEnvelopeDecoder.REVIEW_EVENTS + ".DLT"));
            ConsumerRecord<String, String> dead = await().atMost(TIMEOUT).until(() -> {
                for (ConsumerRecord<String, String> record : consumer.poll(Duration.ofMillis(500))) {
                    if (bad.equals(record.value())) {
                        return record;
                    }
                }
                return null;
            }, found -> found != null);
            assertThat(dead.key()).isEqualTo(course.toString());
        }
    }

    private void send(String topic, UUID key, String type, Map<String, Object> payload) throws Exception {
        kafka.send(topic, key.toString(), Events.envelope(UUID.randomUUID(), type, payload)).get(10, TimeUnit.SECONDS);
    }

    private List<Notification> mine(UUID recipient) {
        return notifications.findAllByRecipientId(recipient, Pageable.unpaged()).getContent();
    }
}
