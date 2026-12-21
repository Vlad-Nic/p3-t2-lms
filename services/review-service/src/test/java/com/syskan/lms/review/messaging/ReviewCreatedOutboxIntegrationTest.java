package com.syskan.lms.review.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import com.syskan.lms.review.application.ReviewService;
import com.syskan.lms.review.common.ApiException;
import com.syskan.lms.review.domain.EligibilityProjection;
import com.syskan.lms.review.domain.OutboxEvent;
import com.syskan.lms.review.domain.OutboxStatus;
import com.syskan.lms.review.domain.Review;
import com.syskan.lms.review.infrastructure.EligibilityProjectionRepository;
import com.syskan.lms.review.infrastructure.OutboxRepository;
import com.syskan.lms.review.support.KafkaTestBase;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ReviewCreatedOutboxIntegrationTest extends KafkaTestBase {

    private static final Duration TIMEOUT = Duration.ofSeconds(45);

    @DynamicPropertySource
    static void outboxProperties(DynamicPropertyRegistry registry) {
        registry.add("lms.outbox.enabled", () -> true);
        registry.add("lms.outbox.poll-delay-ms", () -> 200);
    }

    @Autowired ReviewService reviews;
    @Autowired EligibilityProjectionRepository eligibility;
    @Autowired OutboxRepository outbox;

    private final JsonMapper json = JsonMapper.builder().build();

    @BeforeAll
    void topics() throws Exception {
        createTopics(ReviewEventOutbox.TOPIC);
    }

    @Test
    void createdReviewIsPublishedToReviewEvents() {
        UUID enrollment = UUID.randomUUID(), learner = UUID.randomUUID(), course = UUID.randomUUID();
        eligibility.save(new EligibilityProjection(enrollment, learner, course, Instant.now()));

        Review review = reviews.createReview(enrollment, learner, 4, "Solid course");

        OutboxEvent row = await().atMost(TIMEOUT).until(() -> outbox.findByAggregateId(review.getId()),
                rows -> rows.size() == 1 && rows.get(0).getStatus() == OutboxStatus.SENT).get(0);
        assertThat(row.getTopic()).isEqualTo("lms.review.events");
        assertThat(row.getMessageKey()).isEqualTo(course);
        assertThat(row.getPublishedAt()).isNotNull();

        ConsumerRecord<String, String> record = readFromTopic(row.getId().toString());
        assertThat(record.key()).isEqualTo(course.toString());
        JsonNode envelope = json.readTree(record.value());
        assertThat(envelope.path("eventId").asString()).isEqualTo(row.getId().toString());
        assertThat(envelope.path("eventType").asString()).isEqualTo("ReviewCreated");
        assertThat(envelope.path("schemaVersion").asInt()).isEqualTo(1);
        assertThat(Instant.parse(envelope.path("occurredAt").asString())).isNotNull();
        JsonNode payload = envelope.path("payload");
        assertThat(payload.path("reviewId").asString()).isEqualTo(review.getId().toString());
        assertThat(payload.path("courseId").asString()).isEqualTo(course.toString());
        assertThat(payload.path("enrollmentId").asString()).isEqualTo(enrollment.toString());
        assertThat(payload.path("learnerId").asString()).isEqualTo(learner.toString());
        assertThat(payload.path("rating").asInt()).isEqualTo(4);
        assertThat(Instant.parse(payload.path("createdAt").asString())).isEqualTo(review.getCreatedAt());
    }

    @Test
    void rejectedReviewWritesNoEvent() {
        UUID enrollment = UUID.randomUUID(), learner = UUID.randomUUID();
        eligibility.save(new EligibilityProjection(enrollment, learner, UUID.randomUUID(), Instant.now()));
        Review first = reviews.createReview(enrollment, learner, 5, null);

        assertThatThrownBy(() -> reviews.createReview(enrollment, learner, 3, null)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> reviews.createReview(UUID.randomUUID(), learner, 3, null))
                .isInstanceOf(ApiException.class);

        assertThat(outbox.findByAggregateId(first.getId())).hasSize(1);
        assertThat(outbox.findAll().stream().filter(e -> e.getPayload().contains(enrollment.toString())))
                .hasSize(1);
    }

    private ConsumerRecord<String, String> readFromTopic(String eventId) {
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, "review-events-reader-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class))) {
            consumer.subscribe(List.of(ReviewEventOutbox.TOPIC));
            return await().atMost(TIMEOUT).until(() -> {
                for (ConsumerRecord<String, String> record : consumer.poll(Duration.ofMillis(500))) {
                    if (record.value().contains(eventId)) {
                        return record;
                    }
                }
                return null;
            }, found -> found != null);
        }
    }
}
