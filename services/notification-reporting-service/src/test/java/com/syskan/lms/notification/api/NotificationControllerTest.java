package com.syskan.lms.notification.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.syskan.lms.notification.application.NotificationService;
import com.syskan.lms.notification.application.ReportSummary;
import com.syskan.lms.notification.application.UnreadCount;
import com.syskan.lms.notification.common.ApiException;
import com.syskan.lms.notification.common.GlobalExceptionHandler;
import com.syskan.lms.notification.domain.Notification;
import com.syskan.lms.notification.domain.NotificationType;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.data.core.TypeInformation;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.ErrorResponseException;

@ExtendWith(MockitoExtension.class)
class NotificationControllerTest {

    @Mock
    private NotificationService notificationService;

    private MockMvc mvc;

    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new NotificationController(notificationService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build();
    }

    @Test
    void myNotificationsDefaultToNewestFirstPagesOf20() throws Exception {
        Notification n = notification();
        when(notificationService.getMyNotifications(eq(userId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(n), PageRequest.of(0, 20), 1));

        mvc.perform(get("/api/v1/notifications").principal(caller(userId, "LEARNER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(n.getId().toString()))
                .andExpect(jsonPath("$.content[0].type").value("ENROLLMENT_CONFIRMED"))
                .andExpect(jsonPath("$.content[0].title").value("Enrollment confirmed"))
                .andExpect(jsonPath("$.content[0].read").value(false))
                .andExpect(jsonPath("$.totalElements").value(1));

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(notificationService).getMyNotifications(eq(userId), pageable.capture());
        assertThat(pageable.getValue().getPageSize()).isEqualTo(20);
        assertThat(pageable.getValue().getSort().getOrderFor("createdAt").getDirection()).isEqualTo(Sort.Direction.DESC);
    }

    @Test
    void sortingByAnUnknownFieldIs400() throws Exception {
        when(notificationService.getMyNotifications(eq(userId), any(Pageable.class)))
                .thenThrow(new PropertyReferenceException("bogus", TypeInformation.of(Notification.class), List.of()));

        mvc.perform(get("/api/v1/notifications").principal(caller(userId, "LEARNER")).param("sort", "bogus"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_SORT"));
    }

    @Test
    void unreadCountIsForTheCaller() throws Exception {
        when(notificationService.unreadCount(userId)).thenReturn(new UnreadCount(27));

        mvc.perform(get("/api/v1/notifications/unread-count").principal(caller(userId, "LEARNER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unread").value(27));
    }

    @Test
    void markReadReturnsTheUpdatedNotification() throws Exception {
        Notification n = notification();
        n.markRead();
        when(notificationService.markRead(n.getId(), userId)).thenReturn(n);

        mvc.perform(patch("/api/v1/notifications/{id}/read", n.getId()).principal(caller(userId, "LEARNER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true))
                .andExpect(jsonPath("$.readAt").exists());
    }

    @Test
    void markReadErrorsKeepTheirStatusAndCode() throws Exception {
        UUID id = UUID.randomUUID();
        when(notificationService.markRead(id, userId)).thenThrow(new ApiException(HttpStatus.FORBIDDEN,
                "NOTIFICATION_NOT_ALLOWED", "Only the recipient can mark this notification as read"));

        mvc.perform(patch("/api/v1/notifications/{id}/read", id).principal(caller(userId, "LEARNER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOTIFICATION_NOT_ALLOWED"))
                .andExpect(jsonPath("$.path").value("/api/v1/notifications/" + id + "/read"))
                .andExpect(jsonPath("$.fieldErrors").isEmpty());
    }

    @Test
    void invalidNotificationIdIs400() throws Exception {
        mvc.perform(patch("/api/v1/notifications/{id}/read", "nope").principal(caller(userId, "LEARNER")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
    }

    @Test
    void adminGetsTheSummary() throws Exception {
        Map<NotificationType, Long> byType = new EnumMap<>(NotificationType.class);
        byType.put(NotificationType.ENROLLMENT_CONFIRMED, 2L);
        when(notificationService.getSummary()).thenReturn(new ReportSummary(3, 1, byType));

        mvc.perform(get("/api/v1/admin/reports/summary").principal(caller(UUID.randomUUID(), "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalNotifications").value(3))
                .andExpect(jsonPath("$.unreadNotifications").value(1))
                .andExpect(jsonPath("$.notificationsByType.ENROLLMENT_CONFIRMED").value(2));
    }

    @Test
    void wrongHttpMethodKeepsSpringsStatus() throws Exception {
        mvc.perform(delete("/api/v1/notifications").principal(caller(userId, "LEARNER")))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
    }

    @Test
    void nonStandardStatusFromSpringIsPassedThrough() throws Exception {
        when(notificationService.getSummary()).thenThrow(new ErrorResponseException(HttpStatusCode.valueOf(499)));

        mvc.perform(get("/api/v1/admin/reports/summary").principal(caller(UUID.randomUUID(), "ADMIN")))
                .andExpect(status().is(499))
                .andExpect(jsonPath("$.code").value("REQUEST_FAILED"));
    }

    @Test
    void unexpectedErrorsBecome500WithoutDetails() throws Exception {
        when(notificationService.getSummary()).thenThrow(new IllegalStateException("secret"));

        mvc.perform(get("/api/v1/admin/reports/summary").principal(caller(UUID.randomUUID(), "ADMIN")))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").value("Unexpected error"));
    }

    private Notification notification() {
        return new Notification(userId, NotificationType.ENROLLMENT_CONFIRMED, "Enrollment confirmed",
                "You are enrolled", UUID.randomUUID().toString());
    }

    private static JwtAuthenticationToken caller(UUID id, String role) {
        Jwt jwt = Jwt.withTokenValue("token").header("alg", "RS256").subject(id.toString())
                .claim("roles", List.of(role)).build();
        return new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_" + role)));
    }
}
