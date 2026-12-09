package com.revature.p2.team.lms.notification.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.revature.p2.team.lms.common.exceptions.ConflictException;
import com.revature.p2.team.lms.common.security.AuthenticatedUser;
import com.revature.p2.team.lms.common.security.RoleName;
import com.revature.p2.team.lms.course.enums.CourseStatus;
import com.revature.p2.team.lms.course.service.CourseManagementService;
import com.revature.p2.team.lms.course.service.CourseService;
import com.revature.p2.team.lms.notification.repository.NotificationRepository;
import java.util.List;
import java.util.Set;
import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@ActiveProfiles("test")
class CoursePublicationNotificationTest {

    private static final String COURSE_TITLE = "Publishing test course";
    private static final String CATEGORY_NAME = "Publication test category";
    private static final String TRAINER_EMAIL = "course-publish-trainer@example.test";

    @Autowired
    private CourseService courseService;

    @Autowired
    private CourseManagementService courseManagementService;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate transactions;
    private PublicationFixture fixture;

    @BeforeEach
    void createCommittedDraft() {
        transactions = new TransactionTemplate(transactionManager);
        fixture = transactions.execute(status -> {
            Long trainerId = createTrainer(TRAINER_EMAIL);
            Long otherTrainerId = createTrainer("course-publish-other@example.test");
            jdbc.update("INSERT INTO course_categories (name) VALUES (?)", CATEGORY_NAME);
            Long categoryId = jdbc.queryForObject("SELECT id FROM course_categories WHERE name = ?",
                    Long.class, CATEGORY_NAME);

            Long courseId = courseService.createDraft(COURSE_TITLE, "Test description").getId();
            courseService.assignTrainer(courseId, trainerId);
            courseService.assignCategory(courseId, categoryId);
            courseService.addObjective(courseId, "Verify the course publication event");
            return new PublicationFixture(courseId, categoryId, trainerId, otherTrainerId);
        });
    }

    @AfterEach
    void removeCommittedFixture() {
        if (fixture == null) {
            return;
        }
        transactions.executeWithoutResult(status -> {
            jdbc.update("DELETE FROM notifications WHERE recipient_id IN (?, ?)",
                    fixture.trainerId(), fixture.otherTrainerId());
            jdbc.update("DELETE FROM course_objectives WHERE course_id = ?", fixture.courseId());
            jdbc.update("DELETE FROM courses WHERE id = ?", fixture.courseId());
            jdbc.update("DELETE FROM course_categories WHERE id = ?", fixture.categoryId());
            jdbc.update("DELETE FROM user_roles WHERE user_id IN (?, ?)", fixture.trainerId(), fixture.otherTrainerId());
            jdbc.update("DELETE FROM users WHERE id IN (?, ?)", fixture.trainerId(), fixture.otherTrainerId());
        });
    }

    @Test
    void concurrentPublicationsCreateOneNotificationForTheAssignedTrainer() throws Exception {
        var start = new CyclicBarrier(2);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> tryPublish(start));
            var second = executor.submit(() -> tryPublish(start));

            assertThat(List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(true, false);
        }

        assertThat(courseService.getCourse(fixture.courseId()).getStatus()).isEqualTo(CourseStatus.PUBLISHED);
        assertThat(notificationRepository.findAllByRecipientIdAndActiveTrueOrderByCreatedAtDescIdDesc(fixture.trainerId()))
                .singleElement()
                .satisfies(notification -> {
                    assertThat(notification.getTitle()).isEqualTo("Course published: " + COURSE_TITLE);
                    assertThat(notification.isRead()).isFalse();
                });
        assertThat(notificationRepository.findAllByRecipientIdAndActiveTrueOrderByCreatedAtDescIdDesc(fixture.otherTrainerId()))
                .isEmpty();
    }

    @Test
    void rollingBackPublicationRollsBackTheNotification() {
        transactions.executeWithoutResult(status -> {
            assertThat(publishAsTrainer()).isEqualTo(CourseStatus.PUBLISHED);
            assertThat(notificationRepository.findAllByRecipientIdAndActiveTrueOrderByCreatedAtDescIdDesc(fixture.trainerId()))
                    .hasSize(1);
            status.setRollbackOnly();
        });

        assertThat(courseService.getCourse(fixture.courseId()).getStatus()).isEqualTo(CourseStatus.DRAFT);
        assertThat(notificationRepository.findAllByRecipientIdAndActiveTrueOrderByCreatedAtDescIdDesc(fixture.trainerId()))
                .isEmpty();
    }

    private boolean tryPublish(CyclicBarrier start) {
        try {
            transactions.executeWithoutResult(status -> {
                awaitBothTransactions(start);
                assertThat(publishAsTrainer()).isEqualTo(CourseStatus.PUBLISHED);
            });
            return true;
        } catch (ConflictException conflict) {
            assertThat(conflict.getCode()).isEqualTo("INVALID_STATUS");
            return false;
        }
    }

    private static void awaitBothTransactions(CyclicBarrier start) {
        try {
            start.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Interrupted while waiting for both publication transactions", interrupted);
        } catch (BrokenBarrierException | TimeoutException failure) {
            throw new AssertionError("Both publication transactions did not start", failure);
        }
    }

    private CourseStatus publishAsTrainer() {
        var user = new AuthenticatedUser(fixture.trainerId(), TRAINER_EMAIL, Set.of(RoleName.TRAINER));
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new TestingAuthenticationToken(user, null, "ROLE_TRAINER"));
        SecurityContextHolder.setContext(context);
        try {
            return courseManagementService.publish(fixture.courseId()).status();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private Long createTrainer(String email) {
        jdbc.update("INSERT INTO users (email, password_hash, first_name, last_name) VALUES (?, ?, ?, ?)",
                email, "test-password-hash", "Test", "Trainer");
        Long id = jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
        jdbc.update("INSERT INTO user_roles (user_id, role_id) SELECT ?, id FROM roles WHERE name = 'TRAINER'", id);
        return id;
    }

    private record PublicationFixture(Long courseId, Long categoryId, Long trainerId, Long otherTrainerId) {
    }
}
