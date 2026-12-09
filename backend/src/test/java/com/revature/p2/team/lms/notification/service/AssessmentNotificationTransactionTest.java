package com.revature.p2.team.lms.notification.service;

import com.revature.p2.team.lms.enrollment.event.AssessmentCompleted;
import com.revature.p2.team.lms.notification.repository.NotificationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class AssessmentNotificationTransactionTest {
    @Autowired ApplicationEventPublisher publisher;
    @Autowired NotificationRepository notifications;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactionManager;

    @Test void notificationCommitsOrRollsBackWithPublishingTransaction() {
        var tx = new TransactionTemplate(transactionManager);
        String email = "m4-assessment-notification-transaction@example.test";
        Long learnerId = tx.execute(status -> {
            jdbc.update("INSERT INTO users (email, password_hash, first_name, last_name) VALUES (?, ?, ?, ?)",
                    email, "test-hash", "Test", "Learner");
            return jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
        });
        try {
            var event = new AssessmentCompleted(learnerId, 1L, 2L, 3L, "Java Basics", 8, 10, true);
            tx.executeWithoutResult(status -> {
                publisher.publishEvent(event);
                status.setRollbackOnly();
            });
            assertThat(notifications.findAllByRecipientIdAndActiveTrueOrderByCreatedAtDescIdDesc(learnerId)).isEmpty();
            tx.executeWithoutResult(status -> publisher.publishEvent(event));
            assertThat(notifications.findAllByRecipientIdAndActiveTrueOrderByCreatedAtDescIdDesc(learnerId))
                    .singleElement().satisfies(n -> {
                        assertThat(n.getTitle()).isEqualTo("Java Basics result: passed (8/10)");
                        assertThat(n.isRead()).isFalse();
                    });
        } finally {
            tx.executeWithoutResult(status -> {
                jdbc.update("DELETE FROM notifications WHERE recipient_id = ?", learnerId);
                jdbc.update("DELETE FROM users WHERE id = ?", learnerId);
            });
        }
    }
}
