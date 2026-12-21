package com.syskan.lms.enrollment.infrastructure;

import com.syskan.lms.enrollment.domain.EnrollmentSaga;
import com.syskan.lms.enrollment.domain.SagaStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EnrollmentSagaRepository extends JpaRepository<EnrollmentSaga, UUID> {
    Optional<EnrollmentSaga> findByEnrollmentId(UUID enrollmentId);

    // Unlocked candidate scan only; expiry transactions recheck state and time under the row lock.
    List<EnrollmentSaga> findByStatusAndDeadlineAtLessThanEqualOrderByDeadlineAtAscIdAsc(
            SagaStatus status, Instant now, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from EnrollmentSaga s where s.id = :id")
    Optional<EnrollmentSaga> findByIdForUpdate(@Param("id") UUID id);
}
