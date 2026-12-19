package com.syskan.lms.notification.api;

import com.syskan.lms.notification.application.NotificationService;
import com.syskan.lms.notification.application.ReportSummary;
import com.syskan.lms.notification.common.ApiException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Arrays;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Notifications", description = "Learner notifications and admin reporting")
public class NotificationController {

    static final String USER_ID = "X-User-Id";
    static final String USER_ROLES = "X-User-Roles";

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping("/notifications")
    @Operation(summary = "The caller's own notifications, newest first, paged")
    public PageResponse<NotificationResponse> getMyNotifications(@RequestHeader(USER_ID) UUID userId,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return PageResponse.from(notificationService.getMyNotifications(userId, pageable).map(NotificationResponse::from));
    }

    @PatchMapping("/notifications/{notificationId}/read")
    @Operation(summary = "Mark one of the caller's notifications as read")
    public NotificationResponse markRead(@PathVariable UUID notificationId, @RequestHeader(USER_ID) UUID userId) {
        return NotificationResponse.from(notificationService.markRead(notificationId, userId));
    }

    @GetMapping("/admin/reports/summary")
    @Operation(summary = "Notification counts for the admin dashboard (admin)")
    public ReportSummary getSummary(@RequestHeader(value = USER_ROLES, defaultValue = "") String roles) {
        requireAdmin(roles);
        return notificationService.getSummary();
    }

    private static void requireAdmin(String roles) {
        boolean admin = Arrays.stream(roles.split(","))
                .map(String::trim)
                .anyMatch("ADMIN"::equalsIgnoreCase);
        if (!admin) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ADMIN_ONLY", "Only an admin can view reports");
        }
    }
}
