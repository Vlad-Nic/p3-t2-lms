package com.revature.p2.team.lms.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.revature.p2.team.lms.common.exceptions.NotFoundException;
import com.revature.p2.team.lms.common.security.AuthenticatedUser;
import com.revature.p2.team.lms.common.security.CurrentUser;
import com.revature.p2.team.lms.common.security.RoleName;
import com.revature.p2.team.lms.course.service.CourseStatistics;
import com.revature.p2.team.lms.enrollment.event.AssessmentCompleted;
import com.revature.p2.team.lms.enrollment.event.AssessmentPublished;
import com.revature.p2.team.lms.enrollment.event.EnrollmentConfirmed;
import com.revature.p2.team.lms.enrollment.service.EnrollmentService;
import com.revature.p2.team.lms.identity.service.IdentityService;
import com.revature.p2.team.lms.notification.dto.AdminReportSummary;
import com.revature.p2.team.lms.notification.dto.NotificationResponse;
import com.revature.p2.team.lms.notification.model.Notification;
import com.revature.p2.team.lms.notification.repository.NotificationRepository;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class NotificationReportingServiceTest {

    private static final Long LEARNER_ID = 7L;
    private static final Long NOTIFICATION_ID = 23L;
    private static final String TITLE = "Enrollment confirmed";
    private static final AuthenticatedUser ADMIN =
            new AuthenticatedUser(1L, "admin@example.test", Set.of(RoleName.ADMIN));

    @Mock
    private NotificationRepository repository;

    @Mock
    private CurrentUser currentUser;

    @Mock
    private IdentityService identityService;

    @Mock
    private EnrollmentService enrollmentService;

    @Mock
    private CourseStatistics courseStatistics;

    private NotificationReportingService service;

    @BeforeEach
    void setUp() {
        service = new NotificationReportingService(
                repository, currentUser, identityService, enrollmentService, Optional.of(courseStatistics));
    }

    @Test
    void reportsTheExactCountsFromEachModule() {
        when(currentUser.require()).thenReturn(ADMIN);
        when(identityService.countActiveUsers()).thenReturn(11L);
        when(courseStatistics.countActiveCourses()).thenReturn(2L);
        when(enrollmentService.countActiveEnrollments()).thenReturn(17L);
        when(enrollmentService.countActiveCompletions()).thenReturn(5L);

        assertThat(service.getAdminSummary()).isEqualTo(new AdminReportSummary(11L, 2L, 17L, 5L));
    }

    @Test
    void usesZeroCoursesWhenTheCatalogCounterIsUnavailable() {
        NotificationReportingService withoutCatalog = new NotificationReportingService(
                repository, currentUser, identityService, enrollmentService, Optional.empty());

        when(currentUser.require()).thenReturn(ADMIN);
        when(identityService.countActiveUsers()).thenReturn(11L);
        when(enrollmentService.countActiveEnrollments()).thenReturn(17L);
        when(enrollmentService.countActiveCompletions()).thenReturn(5L);

        assertThat(withoutCatalog.getAdminSummary()).isEqualTo(new AdminReportSummary(11L, 0L, 17L, 5L));
    }

    @Test
    void deniesLearnersBeforeLookingUpCounts() {
        when(currentUser.require()).thenReturn(
                new AuthenticatedUser(LEARNER_ID, "learner@example.test", Set.of(RoleName.LEARNER)));

        assertThatThrownBy(service::getAdminSummary).isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(identityService, enrollmentService, courseStatistics);
    }

    @Test
    void mapsTheSignedInLearnersNotificationsToResponses() {
        Notification notification = mock(Notification.class);
        when(notification.getId()).thenReturn(NOTIFICATION_ID);
        when(notification.getTitle()).thenReturn(TITLE);
        when(notification.isRead()).thenReturn(true);
        when(currentUser.id()).thenReturn(LEARNER_ID);
        when(repository.findAllByRecipientIdAndActiveTrueOrderByCreatedAtDescIdDesc(LEARNER_ID))
                .thenReturn(List.of(notification));

        assertThat(service.listMine()).containsExactly(new NotificationResponse(NOTIFICATION_ID, TITLE, true));
    }

    @Test
    void marksAnOwnedUnreadNotificationAndRecordsTheActor() {
        Notification notification = new Notification(LEARNER_ID, TITLE);
        when(currentUser.id()).thenReturn(LEARNER_ID);
        when(repository.findByIdAndRecipientIdAndActiveTrue(NOTIFICATION_ID, LEARNER_ID))
                .thenReturn(Optional.of(notification));

        service.markRead(NOTIFICATION_ID);

        assertThat(notification.isRead()).isTrue();
        assertThat(notification.getModifiedBy()).isEqualTo(LEARNER_ID.toString());
    }

    @Test
    void preservesAuditFieldsWhenTheNotificationIsAlreadyRead() {
        Notification notification = new Notification(LEARNER_ID, TITLE);
        notification.markRead();
        notification.setModifiedBy("original-actor");
        when(currentUser.id()).thenReturn(LEARNER_ID);
        when(repository.findByIdAndRecipientIdAndActiveTrue(NOTIFICATION_ID, LEARNER_ID))
                .thenReturn(Optional.of(notification));

        service.markRead(NOTIFICATION_ID);

        assertThat(notification.isRead()).isTrue();
        assertThat(notification.getModifiedBy()).isEqualTo("original-actor");
    }

    @Test
    void returnsNotFoundWhenTheLearnerHasNoMatchingNotification() {
        when(currentUser.id()).thenReturn(LEARNER_ID);
        when(repository.findByIdAndRecipientIdAndActiveTrue(NOTIFICATION_ID, LEARNER_ID))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.markRead(NOTIFICATION_ID)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void storesAnUnreadNotificationWhenAnEnrolmentIsConfirmed() {
        service.onEnrollmentConfirmed(new EnrollmentConfirmed(LEARNER_ID));

        ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getRecipientId()).isEqualTo(LEARNER_ID);
        assertThat(saved.getValue().getTitle()).isEqualTo(TITLE);
        assertThat(saved.getValue().isRead()).isFalse();
    }
    @Test
    void storesResultNotificationForAttemptOwner() {
        service.onAssessmentCompleted(new AssessmentCompleted(
                LEARNER_ID, 3L, 4L, 5L, "Java Basics", 8, 10, true));
        ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getRecipientId()).isEqualTo(LEARNER_ID);
        assertThat(saved.getValue().getTitle()).isEqualTo("Java Basics result: passed (8/10)");
        assertThat(saved.getValue().isRead()).isFalse();
    }

    @Test
    void storesFailedResultNotificationWithRecordedScore() {
        service.onAssessmentCompleted(new AssessmentCompleted(
                LEARNER_ID, 3L, 4L, 5L, "Java Basics", 2, 10, false));
        ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getTitle()).isEqualTo("Java Basics result: not passed (2/10)");
    }

    @Test
    void longAssessmentTitlesKeepTheFullOutcomeAndScore() {
        String result = " result: not passed (2/10)";
        String prefix = "A".repeat(Notification.MAX_TITLE_LENGTH - result.length() - 2);
        String longTitle = prefix + "📘 Assessment";
        service.onAssessmentCompleted(new AssessmentCompleted(
                LEARNER_ID, 3L, 4L, 5L, longTitle, 2, 10, false));

        ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getTitle()).isEqualTo(prefix + "…" + result);
    }

    @Test
    void publicationNotifiesOnlyActiveEnrolledLearners() {
        when(enrollmentService.getEnrolledLearnerIds(3L)).thenReturn(List.of(LEARNER_ID, 8L));
        when(identityService.isActiveUserWithRole(LEARNER_ID, RoleName.LEARNER)).thenReturn(true);
        when(identityService.isActiveUserWithRole(8L, RoleName.LEARNER)).thenReturn(false);
        service.onAssessmentPublished(new AssessmentPublished(3L, 4L, "Java Basics"));
        ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getRecipientId()).isEqualTo(LEARNER_ID);
        assertThat(saved.getValue().getTitle()).isEqualTo("Java Basics is available");
    }

    @Test
    void publicationWithoutEnrollmentsCreatesNoNotifications() {
        when(enrollmentService.getEnrolledLearnerIds(3L)).thenReturn(List.of());
        service.onAssessmentPublished(new AssessmentPublished(3L, 4L, "Java Basics"));
        verifyNoInteractions(repository, identityService);
    }
}
