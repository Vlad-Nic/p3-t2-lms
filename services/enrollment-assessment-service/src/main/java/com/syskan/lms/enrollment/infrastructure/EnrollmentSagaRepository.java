package com.syskan.lms.enrollment.infrastructure;

import com.syskan.lms.enrollment.domain.EnrollmentSaga;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface EnrollmentSagaRepository extends JpaRepository<EnrollmentSaga, UUID> {
    Optional<EnrollmentSaga> findByEnrollmentId(UUID enrollmentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from EnrollmentSaga s where s.id = :id")
    Optional<EnrollmentSaga> findByIdForUpdate(@Param("id") UUID id);
}
