package com.syskan.lms.notification.messaging;

import com.syskan.lms.notification.application.NotificationPreferences;
import com.syskan.lms.notification.domain.Notification;
import com.syskan.lms.notification.domain.NotificationType;
import com.syskan.lms.notification.infrastructure.NotificationRepository;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationProjector {

    static final String CONSUMER = "notification-events";

    private static final Logger log = LoggerFactory.getLogger(NotificationProjector.class);

    private final ProcessedEventStore processed;
    private final CourseDirectory courses;
    private final NotificationRepository notifications;
    private final EventMetrics metrics;
    private final NotificationPreferences preferences;

    public NotificationProjector(ProcessedEventStore processed, CourseDirectory courses,
            NotificationRepository notifications, EventMetrics metrics, NotificationPreferences preferences) {
        this.processed = processed;
        this.courses = courses;
        this.notifications = notifications;
        this.metrics = metrics;
        this.preferences = preferences;
    }

    @Transactional
    public int apply(LmsEvent event) {
        if (!processed.claim(event.eventId(), CONSUMER)) {
            log.info("Skipping duplicate {} eventId={}", event.eventType(), event.eventId());
            metrics.duplicate(event);
            return 0;
        }
        int created = switch (event.eventType()) {
            case "EnrollmentConfirmed" -> enrollmentConfirmed(event);
            case "EnrollmentRejected" -> enrollmentRejected(event);
            case "AssessmentGraded" -> assessmentGraded(event);
            case "CoursePublished" -> coursePublished(event);
            case "CourseArchived" -> courseArchived(event);
            case "ReviewCreated" -> reviewCreated(event);
            default -> throw new InvalidEventException("Unsupported event type " + event.eventType());
        };
        metrics.processed(event);
        return created;
    }

    private int enrollmentConfirmed(LmsEvent event) {
        UUID courseId = event.uuid("courseId");
        UUID learnerId = event.uuid("learnerId");
        courses.addEnrollment(event.uuid("enrollmentId"), courseId, learnerId);
        return notify(event, learnerId, NotificationType.ENROLLMENT_CONFIRMED, "Enrollment confirmed",
                "You are enrolled in " + courseName(courseId) + ".");
    }

    private int enrollmentRejected(LmsEvent event) {
        String reason = event.optionalText("reason");
        return notify(event, event.uuid("learnerId"), NotificationType.ENROLLMENT_REJECTED, "Enrollment rejected",
                "Your enrollment in " + courseName(event.uuid("courseId")) + " was not accepted"
                        + (reason == null ? "." : ": " + reason + "."));
    }

    private int assessmentGraded(LmsEvent event) {
        StringBuilder body = new StringBuilder("Your assessment in ")
                .append(courseName(event.uuid("courseId"))).append(" was graded.");
        String score = event.optionalText("score");
        if (score != null) {
            String maxScore = event.optionalText("maxScore");
            body.append(" Score: ").append(score).append(maxScore == null ? "" : "/" + maxScore).append('.');
        }
        String passed = event.optionalText("passed");
        if (passed != null) {
            body.append(Boolean.parseBoolean(passed) ? " You passed." : " You did not pass.");
        }
        return notify(event, event.uuid("learnerId"), NotificationType.ASSESSMENT_GRADED, "Assessment graded",
                body.toString());
    }

    private int coursePublished(LmsEvent event) {
        courses.saveCourse(event.uuid("courseId"), event.uuid("trainerId"), event.text("title"));
        return 0;
    }

    private int courseArchived(LmsEvent event) {
        UUID courseId = event.uuid("courseId");
        UUID trainerId = event.uuid("trainerId");
        String title = event.text("title");
        courses.saveCourse(courseId, trainerId, title);
        Set<UUID> recipients = new LinkedHashSet<>();
        recipients.add(trainerId);
        recipients.addAll(courses.learnersOf(courseId));
        int created = 0;
        for (UUID recipient : recipients) {
            created += notify(event, recipient, NotificationType.COURSE_ARCHIVED, "Course archived",
                    "\"" + title + "\" has been archived.");
        }
        return created;
    }

    private int reviewCreated(LmsEvent event) {
        UUID courseId = event.uuid("courseId");
        Optional<CourseDirectory.Course> course = courses.findCourse(courseId);
        if (course.isEmpty()) {
            log.warn("ReviewCreated for unknown courseId={}, no trainer to notify", courseId);
            return 0;
        }
        String rating = event.optionalText("rating");
        return notify(event, course.get().trainerId(), NotificationType.REVIEW_POSTED, "New review",
                "A learner reviewed \"" + course.get().title() + "\""
                        + (rating == null ? "." : " and rated it " + rating + "/5."));
    }

    private String courseName(UUID courseId) {
        return courses.findCourse(courseId).map(c -> "\"" + c.title() + "\"").orElse("your course");
    }

    private int notify(LmsEvent event, UUID recipient, NotificationType type, String title, String body) {
        String source = event.eventId().toString();
        if (!preferences.isEnabled(recipient, type)
                || notifications.existsBySourceEventIdAndRecipientId(source, recipient)) {
            return 0;
        }
        notifications.save(new Notification(recipient, type, title, body, source));
        return 1;
    }
}
