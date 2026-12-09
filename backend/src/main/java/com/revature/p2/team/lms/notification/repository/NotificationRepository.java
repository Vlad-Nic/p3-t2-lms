package com.revature.p2.team.lms.notification.repository;

import com.revature.p2.team.lms.notification.model.Notification;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findAllByRecipientIdAndActiveTrueOrderByCreatedAtDescIdDesc(Long recipientId);

    Optional<Notification> findByIdAndRecipientIdAndActiveTrue(Long id, Long recipientId);
}
