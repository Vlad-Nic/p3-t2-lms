package com.syskan.lms.notification.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.syskan.lms.notification.common.ApiException;
import com.syskan.lms.notification.domain.NotificationType;
import com.syskan.lms.notification.support.MySqlTestBase;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class NotificationPreferencesTest extends MySqlTestBase {

    @Autowired NotificationPreferences preferences;

    private final UUID user = UUID.randomUUID();

    @Test
    void everyTypeIsOnByDefault() {
        assertThat(preferences.forUser(user)).hasSize(NotificationType.values().length).containsOnlyKeys(NotificationType.values())
                .allSatisfy((type, enabled) -> assertThat(enabled).isTrue());
        assertThat(preferences.isEnabled(user, NotificationType.REVIEW_POSTED)).isTrue();
    }

    @Test
    void updatesOnlyTheTypesSentAndCanTurnThemBackOn() {
        Map<NotificationType, Boolean> after = preferences.update(user, Map.of("REVIEW_POSTED", false));

        assertThat(after).containsEntry(NotificationType.REVIEW_POSTED, false)
                .containsEntry(NotificationType.ENROLLMENT_CONFIRMED, true);
        assertThat(preferences.isEnabled(user, NotificationType.REVIEW_POSTED)).isFalse();
        assertThat(preferences.isEnabled(UUID.randomUUID(), NotificationType.REVIEW_POSTED)).isTrue();

        preferences.update(user, Map.of("REVIEW_POSTED", true));
        assertThat(preferences.isEnabled(user, NotificationType.REVIEW_POSTED)).isTrue();
    }

    @Test
    void rejectsEmptyUnknownOrNullChanges() {
        Map<String, Boolean> nullValue = new HashMap<>();
        nullValue.put("REVIEW_POSTED", null);

        assertInvalid(() -> preferences.update(user, Map.of()));
        assertInvalid(() -> preferences.update(user, null));
        assertInvalid(() -> preferences.update(user, Map.of("NOT_A_TYPE", false)));
        assertInvalid(() -> preferences.update(user, nullValue));
        assertThat(preferences.isEnabled(user, NotificationType.REVIEW_POSTED)).isTrue();
    }

    private static void assertInvalid(org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getCode()).isEqualTo("INVALID_PREFERENCE"));
    }
}
