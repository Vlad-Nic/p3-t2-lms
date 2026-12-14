package com.revature.p3.lms.contentservice.infrastructure;

import java.util.UUID;

import org.springframework.stereotype.Component;

@Component
public class StubEnrollmentClient implements EnrollmentClient {

    @Override
    public void synchronizeCompletion(UUID learnerId, UUID courseId) {

        // Temporary implementation.
        // Real enrollment integration will be added later.

    }
}