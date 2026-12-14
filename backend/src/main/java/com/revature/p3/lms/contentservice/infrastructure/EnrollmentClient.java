package com.revature.p3.lms.contentservice.infrastructure;

import java.util.UUID;

public interface EnrollmentClient {

    void synchronizeCompletion(UUID learnerId, UUID courseId);

}