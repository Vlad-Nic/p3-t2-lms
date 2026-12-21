package com.syskan.lms.notification.api;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.syskan.lms.notification.application.NotificationPreferences;
import com.syskan.lms.notification.common.ApiException;
import com.syskan.lms.notification.common.GlobalExceptionHandler;
import com.syskan.lms.notification.domain.NotificationType;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class NotificationPreferenceControllerTest {

    private final NotificationPreferences preferences = mock(NotificationPreferences.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new NotificationPreferenceController(preferences))
            .setControllerAdvice(new GlobalExceptionHandler()).build();
    private final UUID user = UUID.randomUUID();

    @Test
    void returnsTheCallersPreferences() throws Exception {
        when(preferences.forUser(user)).thenReturn(Map.of(NotificationType.REVIEW_POSTED, false));

        mvc.perform(get("/api/v1/notifications/preferences").principal(caller()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.REVIEW_POSTED").value(false));
    }

    @Test
    void updatesTheCallersPreferences() throws Exception {
        when(preferences.update(user, Map.of("REVIEW_POSTED", false)))
                .thenReturn(Map.of(NotificationType.REVIEW_POSTED, false, NotificationType.COURSE_ARCHIVED, true));

        mvc.perform(put("/api/v1/notifications/preferences").principal(caller())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"REVIEW_POSTED\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.REVIEW_POSTED").value(false))
                .andExpect(jsonPath("$.COURSE_ARCHIVED").value(true));
    }

    @Test
    void invalidChangesAre400() throws Exception {
        when(preferences.update(user, Map.of("NOPE", true)))
                .thenThrow(new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PREFERENCE", "Unknown notification type NOPE"));

        mvc.perform(put("/api/v1/notifications/preferences").principal(caller())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"NOPE\":true}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PREFERENCE"));
    }

    private JwtAuthenticationToken caller() {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "RS256").subject(user.toString())
                .claim("roles", List.of("LEARNER")).build();
        return new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_LEARNER")));
    }
}
