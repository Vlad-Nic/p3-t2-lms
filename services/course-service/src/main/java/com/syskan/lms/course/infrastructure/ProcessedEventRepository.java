package com.syskan.lms.course.infrastructure;

import com.syskan.lms.course.domain.ProcessedEvent;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, UUID> {
    boolean existsByConsumerNameAndEventId(String consumerName, UUID eventId);
}
