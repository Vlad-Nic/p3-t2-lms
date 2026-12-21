package com.syskan.lms.content.infrastructure;

import java.util.UUID;

public interface EnrollmentClient {

    void synchronizeCompletion(UUID learnerId, UUID courseId);

}