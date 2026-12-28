package com.syskan.lms.notification.api;

import com.syskan.lms.notification.application.NotificationService;
import com.syskan.lms.notification.application.ReportSummary;
import com.syskan.lms.notification.application.UnreadCount;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Notifications", description = "Learner notifications and admin reporting")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping("/notifications")
    @Operation(summary = "The caller's own notifications, newest first, paged")
    public PageResponse<NotificationResponse> getMyNotifications(JwtAuthenticationToken caller,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return PageResponse.from(notificationService.getMyNotifications(userId(caller), pageable)
                .map(NotificationResponse::from));
    }

    @GetMapping("/notifications/unread-count")
    @Operation(summary = "How many of the caller's notifications are unread, across every page")
    public UnreadCount getMyUnreadCount(JwtAuthenticationToken caller) {
        return notificationService.unreadCount(userId(caller));
    }

    @PatchMapping("/notifications/{notificationId}/read")
    @Operation(summary = "Mark one of the caller's notifications as read")
    public NotificationResponse markRead(@PathVariable UUID notificationId, JwtAuthenticationToken caller) {
        return NotificationResponse.from(notificationService.markRead(notificationId, userId(caller)));
    }

    @GetMapping("/admin/reports/summary")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Notification counts for the admin dashboard (admin)")
    public ReportSummary getSummary() {
        return notificationService.getSummary();
    }

    static UUID userId(JwtAuthenticationToken caller) {
        return UUID.fromString(caller.getToken().getSubject());
    }
}
