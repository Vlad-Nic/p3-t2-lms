package com.revature.p2.team.lms.notification.controller;

import com.revature.p2.team.lms.notification.dto.NotificationResponse;
import com.revature.p2.team.lms.notification.service.NotificationReportingService;
import io.swagger.v3.oas.annotations.Operation;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationReportingService service;

    public NotificationController(NotificationReportingService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "List the signed-in user's notifications, newest first")
    public List<NotificationResponse> listMine() {
        return service.listMine();
    }

    @PatchMapping("/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Mark a notification owned by the signed-in user as read")
    public void markRead(@PathVariable("id") Long id) {
        service.markRead(id);
    }
}
