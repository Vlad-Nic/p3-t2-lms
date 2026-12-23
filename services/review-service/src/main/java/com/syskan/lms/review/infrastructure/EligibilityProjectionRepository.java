package com.syskan.lms.review.infrastructure;

import com.syskan.lms.review.domain.EligibilityProjection;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EligibilityProjectionRepository extends JpaRepository<EligibilityProjection, UUID> {

    Optional<EligibilityProjection> findByEnrollmentId(UUID enrollmentId);

    boolean existsByEnrollmentId(UUID enrollmentId);
}
