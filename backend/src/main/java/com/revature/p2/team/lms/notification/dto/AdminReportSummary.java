package com.revature.p2.team.lms.notification.dto;

public record AdminReportSummary(
        long totalUsers,
        long totalCourses,
        long totalEnrolments,
        long totalCompletions) {
}
