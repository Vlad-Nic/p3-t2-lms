package com.syskan.lms.enrollment.infrastructure;

import com.syskan.lms.enrollment.domain.ProcessedEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, UUID> {
    Optional<ProcessedEvent> findByConsumerNameAndEventId(String consumerName, UUID eventId);
}
