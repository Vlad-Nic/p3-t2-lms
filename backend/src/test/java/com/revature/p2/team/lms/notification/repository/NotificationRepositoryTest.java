package com.revature.p2.team.lms.notification.repository;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.revature.p2.team.lms.notification.model.Notification;

import jakarta.persistence.EntityManager;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class NotificationRepositoryTest {

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    @Test
    void findsOnlyNotificationsForTheRequestedRecipient() {
        Long firstUserId = insertUser("notification-first@example.test");
        Long secondUserId = insertUser("notification-second@example.test");

        Notification firstNotification = notificationRepository.saveAndFlush(
                new Notification(firstUserId, "Enrollment confirmed"));
        notificationRepository.saveAndFlush(
                new Notification(secondUserId, "Assessment result available"));

        entityManager.clear();

        assertThat(notificationRepository.findAllByRecipientIdAndActiveTrueOrderByCreatedAtDescIdDesc(firstUserId))
                .extracting(Notification::getId)
                .containsExactly(firstNotification.getId());
    }

    private Long insertUser(String email) {
        jdbcTemplate.update(
                "INSERT INTO users (email, password_hash, first_name, last_name) VALUES (?, ?, ?, ?)",
                email, "test-password-hash", "Test", "Learner");

        return jdbcTemplate.queryForObject(
                "SELECT id FROM users WHERE email = ?", Long.class, email);
    }
}
