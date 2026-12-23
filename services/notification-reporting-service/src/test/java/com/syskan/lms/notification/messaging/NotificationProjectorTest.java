package com.syskan.lms.notification.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.syskan.lms.notification.domain.Notification;
import com.syskan.lms.notification.domain.NotificationType;
import com.syskan.lms.notification.infrastructure.NotificationRepository;
import com.syskan.lms.notification.support.MySqlTestBase;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.data.domain.Pageable;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
class NotificationProjectorTest extends MySqlTestBase {

    @Autowired NotificationProjector projector;
    @Autowired NotificationRepository notifications;
    @Autowired CourseDirectory courses;
    @Autowired JdbcTemplate jdbc;
    @Autowired com.syskan.lms.notification.application.NotificationPreferences preferences;

    private final EventEnvelopeDecoder decoder = new EventEnvelopeDecoder();
    private final UUID trainer = UUID.randomUUID();
    private final UUID course = UUID.randomUUID();
    private final UUID learner = UUID.randomUUID();

    @BeforeEach
    void clean() {
        jdbc.update("DELETE FROM notifications");
        jdbc.update("DELETE FROM processed_events");
        jdbc.update("DELETE FROM course_enrollment");
        jdbc.update("DELETE FROM course_projection");
        jdbc.update("DELETE FROM notification_preferences");
    }

    @Test
    void recipientsWhoTurnedATypeOffAreSkipped() {
        UUID second = UUID.randomUUID();
        courses.addEnrollment(UUID.randomUUID(), course, learner);
        courses.addEnrollment(UUID.randomUUID(), course, second);
        preferences.update(second, java.util.Map.of("COURSE_ARCHIVED", false));
        preferences.update(learner, java.util.Map.of("REVIEW_POSTED", false));

        assertThat(apply(course, "CourseArchived", Map.of("courseId", course, "trainerId", trainer,
                "title", "Legacy SQL"))).isEqualTo(2);
        assertThat(notifications.findAllByRecipientId(second, Pageable.unpaged())).isEmpty();
        assertThat(only(learner).getType()).isEqualTo(NotificationType.COURSE_ARCHIVED);
    }

    @Test
    void enrollmentConfirmedNotifiesTheLearnerWithTheCourseTitle() {
        publishCourse("Spring Boot Microservices");

        assertThat(apply(learner, "EnrollmentConfirmed", Map.of("enrollmentId", UUID.randomUUID(),
                "learnerId", learner, "courseId", course))).isEqualTo(1);

        Notification n = only(learner);
        assertThat(n.getType()).isEqualTo(NotificationType.ENROLLMENT_CONFIRMED);
        assertThat(n.getTitle()).isEqualTo("Enrollment confirmed");
        assertThat(n.getBody()).isEqualTo("You are enrolled in \"Spring Boot Microservices\".");
        assertThat(courses.learnersOf(course)).containsExactly(learner);
    }

    @Test
    void unknownCourseFallsBackToAGenericName() {
        apply(learner, "EnrollmentConfirmed", Map.of("enrollmentId", UUID.randomUUID(),
                "learnerId", learner, "courseId", course));

        assertThat(only(learner).getBody()).isEqualTo("You are enrolled in your course.");
    }

    @Test
    void enrollmentRejectedIncludesTheReasonWhenGiven() {
        apply(learner, "EnrollmentRejected", Map.of("learnerId", learner, "courseId", course,
                "reason", "COURSE_NOT_PUBLISHED"));
        UUID other = UUID.randomUUID();
        apply(other, "EnrollmentRejected", Map.of("learnerId", other, "courseId", course));

        assertThat(only(learner).getBody()).isEqualTo("Your enrollment in your course was not accepted: COURSE_NOT_PUBLISHED.");
        assertThat(only(other).getBody()).isEqualTo("Your enrollment in your course was not accepted.");
        assertThat(only(other).getType()).isEqualTo(NotificationType.ENROLLMENT_REJECTED);
    }

    @Test
    void assessmentGradedShowsScoreAndResultWhenPresent() {
        publishCourse("Java 25");
        UUID failed = UUID.randomUUID(), bare = UUID.randomUUID();

        apply(learner, "AssessmentGraded", Map.of("learnerId", learner, "courseId", course, "score", 85, "maxScore", 100, "passed", true));
        apply(failed, "AssessmentGraded", Map.of("learnerId", failed, "courseId", course, "score", 40, "passed", false));
        apply(bare, "AssessmentGraded", Map.of("learnerId", bare, "courseId", course));

        assertThat(only(learner).getBody()).isEqualTo("Your assessment in \"Java 25\" was graded. Score: 85/100. You passed.");
        assertThat(only(failed).getBody()).isEqualTo("Your assessment in \"Java 25\" was graded. Score: 40. You did not pass.");
        assertThat(only(bare).getBody()).isEqualTo("Your assessment in \"Java 25\" was graded.");
        assertThat(only(bare).getType()).isEqualTo(NotificationType.ASSESSMENT_GRADED);
    }

    @Test
    void courseArchivedNotifiesTheTrainerAndEveryEnrolledLearner() {
        UUID second = UUID.randomUUID();
        courses.addEnrollment(UUID.randomUUID(), course, learner);
        courses.addEnrollment(UUID.randomUUID(), course, second);
        courses.addEnrollment(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());

        assertThat(apply(course, "CourseArchived", Map.of("courseId", course, "trainerId", trainer,
                "title", "Legacy SQL"))).isEqualTo(3);

        for (UUID recipient : List.of(trainer, learner, second)) {
            assertThat(only(recipient).getBody()).isEqualTo("\"Legacy SQL\" has been archived.");
            assertThat(only(recipient).getType()).isEqualTo(NotificationType.COURSE_ARCHIVED);
        }
        assertThat(notifications.count()).isEqualTo(3);
    }

    @Test
    void reviewCreatedNotifiesTheCoursesTrainer() {
        publishCourse("Docker Compose for Teams");
        UUID unrated = UUID.randomUUID();

        apply(course, "ReviewCreated", Map.of("courseId", course, "reviewId", UUID.randomUUID(), "rating", 5));
        assertThat(only(trainer).getBody()).isEqualTo("A learner reviewed \"Docker Compose for Teams\" and rated it 5/5.");
        assertThat(only(trainer).getType()).isEqualTo(NotificationType.REVIEW_POSTED);

        jdbc.update("DELETE FROM notifications");
        apply(course, "ReviewCreated", Map.of("courseId", course, "reviewId", unrated));
        assertThat(only(trainer).getBody()).isEqualTo("A learner reviewed \"Docker Compose for Teams\".");
    }

    @Test
    void reviewForAnUnknownCourseNotifiesNobody() {
        assertThat(apply(course, "ReviewCreated", Map.of("courseId", course, "rating", 3))).isZero();
        assertThat(notifications.count()).isZero();
    }

    @Test
    void republishingACourseUpdatesItsTitle() {
        publishCourse("Old title");
        publishCourse("New title");

        assertThat(courses.findCourse(course)).get().extracting(CourseDirectory.Course::title).isEqualTo("New title");
    }

    @Test
    void redeliveredEventCreatesNothingNew() {
        LmsEvent event = event(learner, "EnrollmentRejected", Map.of("learnerId", learner, "courseId", course));

        assertThat(projector.apply(event)).isEqualTo(1);
        assertThat(projector.apply(event)).isZero();
        assertThat(notifications.count()).isEqualTo(1);
    }

    @Test
    void existingNotificationForTheSameEventAndRecipientIsNotDuplicated() {
        LmsEvent event = event(learner, "EnrollmentRejected", Map.of("learnerId", learner, "courseId", course));
        notifications.save(new Notification(learner, NotificationType.ENROLLMENT_REJECTED, "Enrollment rejected",
                null, event.eventId().toString()));

        assertThat(projector.apply(event)).isZero();
        assertThat(notifications.count()).isEqualTo(1);
    }

    @Test
    void unsupportedEventTypeIsRejected() {
        LmsEvent event = new LmsEvent(UUID.randomUUID(), "SomethingElse", JsonMapper.builder().build().readTree("{}"));

        assertThatThrownBy(() -> projector.apply(event)).isInstanceOf(InvalidEventException.class);
    }

    private void publishCourse(String title) {
        apply(course, "CoursePublished", Map.of("courseId", course, "trainerId", trainer, "title", title));
    }

    private int apply(UUID key, String type, Map<String, Object> payload) {
        return projector.apply(event(key, type, payload));
    }

    private LmsEvent event(UUID key, String type, Map<String, Object> payload) {
        return decoder.decode(new ConsumerRecord<>("topic", 0, 0L, key.toString(),
                Events.envelope(UUID.randomUUID(), type, payload))).orElseThrow();
    }

    private Notification only(UUID recipient) {
        List<Notification> mine = notifications.findAllByRecipientId(recipient, Pageable.unpaged()).getContent();
        assertThat(mine).hasSize(1);
        return mine.get(0);
    }
}
