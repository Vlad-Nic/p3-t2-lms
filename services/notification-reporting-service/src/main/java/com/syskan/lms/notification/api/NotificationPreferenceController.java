package com.syskan.lms.notification.api;

import com.syskan.lms.notification.application.NotificationPreferences;
import com.syskan.lms.notification.domain.NotificationType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notifications/preferences")
@Tag(name = "Notification preferences", description = "Turn notification types on or off for the caller")
public class NotificationPreferenceController {

    private final NotificationPreferences preferences;

    public NotificationPreferenceController(NotificationPreferences preferences) {
        this.preferences = preferences;
    }

    @GetMapping
    @Operation(summary = "The caller's preference for every notification type (default on)")
    public Map<NotificationType, Boolean> get(JwtAuthenticationToken caller) {
        return preferences.forUser(NotificationController.userId(caller));
    }

    @PutMapping
    @Operation(summary = "Turn notification types on or off, e.g. {\"REVIEW_POSTED\": false}")
    public Map<NotificationType, Boolean> update(JwtAuthenticationToken caller, @RequestBody Map<String, Boolean> changes) {
        return preferences.update(NotificationController.userId(caller), changes);
    }
}
