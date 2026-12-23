package com.syskan.lms.notification.application;

import com.syskan.lms.notification.common.ApiException;
import com.syskan.lms.notification.domain.NotificationType;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationPreferences {

    private final JdbcTemplate jdbc;

    public NotificationPreferences(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public boolean isEnabled(UUID userId, NotificationType type) {
        return jdbc.query("SELECT enabled FROM notification_preferences WHERE user_id = ? AND type = ?",
                (rs, row) -> rs.getBoolean("enabled"), userId.toString(), type.name())
                .stream().findFirst().orElse(true);
    }

    @Transactional(readOnly = true)
    public Map<NotificationType, Boolean> forUser(UUID userId) {
        Map<NotificationType, Boolean> preferences = new EnumMap<>(NotificationType.class);
        for (NotificationType type : NotificationType.values()) {
            preferences.put(type, true);
        }
        jdbc.query("SELECT type, enabled FROM notification_preferences WHERE user_id = ?",
                rs -> {
                    preferences.put(NotificationType.valueOf(rs.getString("type")), rs.getBoolean("enabled"));
                }, userId.toString());
        return preferences;
    }

    @Transactional
    public Map<NotificationType, Boolean> update(UUID userId, Map<String, Boolean> changes) {
        if (changes == null || changes.isEmpty()) {
            throw invalid("Send at least one notification type");
        }
        Map<NotificationType, Boolean> parsed = new LinkedHashMap<>();
        changes.forEach((name, enabled) -> {
            if (enabled == null) {
                throw invalid("Preference for " + name + " must be true or false");
            }
            parsed.put(parse(name), enabled);
        });
        parsed.forEach((type, enabled) -> jdbc.update("""
                INSERT INTO notification_preferences (id, user_id, type, enabled)
                VALUES (?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE enabled = VALUES(enabled), version = version + 1
                """, UUID.randomUUID().toString(), userId.toString(), type.name(), enabled));
        return forUser(userId);
    }

    private static NotificationType parse(String name) {
        try {
            return NotificationType.valueOf(name);
        } catch (IllegalArgumentException | NullPointerException e) {
            throw invalid("Unknown notification type " + name);
        }
    }

    private static ApiException invalid(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PREFERENCE", message);
    }
}
