package com.syskan.lms.content.infrastructure;

import java.util.UUID;

import org.springframework.stereotype.Component;

import com.syskan.lms.content.infrastructure.EnrollmentClient;

@Component
public class StubEnrollmentClient implements EnrollmentClient {

    @Override
    public void synchronizeCompletion(UUID learnerId, UUID courseId) {

        // Temporary implementation.
        // Real enrollment integration will be added later.

    }
}