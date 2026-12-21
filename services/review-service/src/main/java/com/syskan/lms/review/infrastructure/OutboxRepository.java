package com.syskan.lms.review.infrastructure;

import com.syskan.lms.review.domain.OutboxEvent;
import com.syskan.lms.review.domain.OutboxStatus;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OutboxRepository extends JpaRepository<OutboxEvent, UUID> {

    @Query("SELECT o.id FROM OutboxEvent o WHERE o.status = :status AND o.nextAttemptAt <= :now "
            + "ORDER BY o.nextAttemptAt, o.createdAt")
    List<UUID> findDueIds(@Param("status") OutboxStatus status, @Param("now") Instant now, Pageable page);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM OutboxEvent o WHERE o.id = :id")
    Optional<OutboxEvent> findByIdForUpdate(@Param("id") UUID id);

    List<OutboxEvent> findByAggregateId(UUID aggregateId);
}
