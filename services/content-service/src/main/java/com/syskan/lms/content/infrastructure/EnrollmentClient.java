package com.syskan.lms.content.infrastructure;

import java.util.UUID;

public interface EnrollmentClient {

    void synchronizeCompletion(UUID learnerId, UUID courseId);

    boolean isEnrolled(UUID learnerId, UUID courseId, String bearerToken);
}