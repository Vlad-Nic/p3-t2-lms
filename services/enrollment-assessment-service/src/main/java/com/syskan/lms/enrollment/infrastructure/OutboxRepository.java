package com.syskan.lms.enrollment.infrastructure;

import com.syskan.lms.enrollment.domain.OutboxEvent;
import com.syskan.lms.enrollment.domain.OutboxStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface OutboxRepository extends JpaRepository<OutboxEvent, UUID> {
    // Candidate scan only. Batch 4 will lock and recheck each row before sending.
    List<OutboxEvent> findByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAtAscCreatedAtAscIdAsc(
            OutboxStatus status, Instant now, Pageable pageable);
}
