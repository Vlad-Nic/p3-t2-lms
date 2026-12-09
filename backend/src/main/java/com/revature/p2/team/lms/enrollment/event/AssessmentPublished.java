package com.revature.p2.team.lms.enrollment.event;

/** Emitted only on a successful draft-to-published transition. */
public record AssessmentPublished(Long courseId, Long assessmentId, String assessmentTitle) {}
