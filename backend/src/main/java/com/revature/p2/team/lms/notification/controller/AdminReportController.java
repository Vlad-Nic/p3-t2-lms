package com.revature.p2.team.lms.notification.controller;

import com.revature.p2.team.lms.notification.dto.AdminReportSummary;
import com.revature.p2.team.lms.notification.service.NotificationReportingService;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/reports")
public class AdminReportController {

    private final NotificationReportingService service;

    public AdminReportController(NotificationReportingService service) {
        this.service = service;
    }

    @GetMapping("/summary")
    @Operation(summary = "Get the LMS summary as an administrator")
    public AdminReportSummary summary() {
        return service.getAdminSummary();
    }
}
