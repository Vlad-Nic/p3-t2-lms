package com.syskan.lms.notification.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.syskan.lms.notification.application.NotificationService;
import com.syskan.lms.notification.application.ReportSummary;
import com.syskan.lms.notification.application.UnreadCount;
import com.syskan.lms.notification.domain.Notification;
import com.syskan.lms.notification.domain.NotificationType;
import com.syskan.lms.notification.support.MySqlTestBase;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.Page;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class NotificationSecurityTest extends MySqlTestBase {

    @Autowired MockMvc mvc;
    @MockitoBean NotificationService notifications;

    private final UUID learner = UUID.randomUUID();

    @Test
    void requestsWithoutATokenAre401() throws Exception {
        mvc.perform(get("/api/v1/notifications"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.path").value("/api/v1/notifications"));
    }

    @Test
    void invalidTokenIs401() throws Exception {
        mvc.perform(get("/api/v1/notifications").header("Authorization", "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void callersSeeTheirOwnNotificationsFromTheTokenSubject() throws Exception {
        when(notifications.getMyNotifications(eq(learner), any())).thenReturn(Page.empty());

        mvc.perform(get("/api/v1/notifications").with(as(learner, "LEARNER")))
                .andExpect(status().isOk());
        verify(notifications).getMyNotifications(eq(learner), any());
    }

    @Test
    void unreadCountNeedsATokenAndUsesItsSubject() throws Exception {
        when(notifications.unreadCount(learner)).thenReturn(new UnreadCount(3));

        mvc.perform(get("/api/v1/notifications/unread-count")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/notifications/unread-count").with(as(learner, "LEARNER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unread").value(3));
        verify(notifications).unreadCount(learner);
    }

    @Test
    void markReadUsesTheTokenSubject() throws Exception {
        Notification n = new Notification(learner, NotificationType.ENROLLMENT_CONFIRMED, "Enrollment confirmed",
                null, UUID.randomUUID().toString());
        when(notifications.markRead(n.getId(), learner)).thenReturn(n);

        mvc.perform(patch("/api/v1/notifications/{id}/read", n.getId()).with(as(learner, "TRAINER")))
                .andExpect(status().isOk());
    }

    @Test
    void onlyAdminsSeeTheSummary() throws Exception {
        when(notifications.getSummary()).thenReturn(new ReportSummary(0, 0, Map.of()));

        mvc.perform(get("/api/v1/admin/reports/summary").with(as(learner, "LEARNER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        verify(notifications, never()).getSummary();

        mvc.perform(get("/api/v1/admin/reports/summary").with(as(UUID.randomUUID(), "ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    void preferencesNeedATokenAndUseItsSubject() throws Exception {
        mvc.perform(get("/api/v1/notifications/preferences")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/notifications/preferences").with(as(UUID.randomUUID(), "TRAINER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.REVIEW_POSTED").value(true));
    }

    @Test
    void healthAndMetricsStayOpenForProbesAndPrometheus() throws Exception {
        mvc.perform(get("/actuator/health/readiness")).andExpect(status().isOk());
        mvc.perform(get("/actuator/prometheus"))
                .andExpect(result -> assertThat(result.getResponse().getStatus()).isNotIn(401, 403));
    }

    private static JwtRequestPostProcessor as(UUID userId, String role) {
        return jwt().jwt(j -> j.subject(userId.toString()).claim("roles", List.of(role)))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
