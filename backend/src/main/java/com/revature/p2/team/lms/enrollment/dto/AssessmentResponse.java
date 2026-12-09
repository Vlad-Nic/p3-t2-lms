package com.revature.p2.team.lms.enrollment.dto;

import com.revature.p2.team.lms.enrollment.enums.AssessmentStatus;
import com.revature.p2.team.lms.enrollment.model.Assessment;

public record AssessmentResponse(

        Long id,
        Long courseId,
        String title,
        String description,
        AssessmentStatus status,
        int passingPercentage

) {

    public static AssessmentResponse from(Assessment assessment) {

        return new AssessmentResponse(
                assessment.getId(),
                assessment.getCourseId(),
                assessment.getTitle(),
                assessment.getDescription(),
                assessment.getStatus(),
                assessment.getPassingPercentage()
        );
    }
}