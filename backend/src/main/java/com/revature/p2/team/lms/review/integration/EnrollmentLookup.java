package com.revature.p2.team.lms.review.integration;

import java.util.Optional;

public interface EnrollmentLookup {

    Optional<EnrollmentSnapshot> findById(Long enrollmentId);
}
