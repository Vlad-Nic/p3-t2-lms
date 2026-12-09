package com.revature.p2.team.lms.enrollment;

import com.revature.p2.team.lms.enrollment.dto.EnrollmentResponse;
import com.revature.p2.team.lms.enrollment.model.Enrollment;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EnrollmentResponseTest {

    @Test
    void from_shouldMapEnrollmentFields() {

        Enrollment enrollment =
                new Enrollment(10L, 100L);

        EnrollmentResponse response =
                EnrollmentResponse.from(enrollment);

        assertEquals(enrollment.getId(), response.id());
        assertEquals(10L, response.learnerId());
        assertEquals(100L, response.courseId());
        assertEquals(enrollment.getStatus(), response.status());
        assertEquals(enrollment.getEnrolledAt(),
                response.enrolledAt());
    }
}