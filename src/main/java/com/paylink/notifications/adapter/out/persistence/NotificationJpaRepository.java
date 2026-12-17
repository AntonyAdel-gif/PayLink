package com.paylink.notifications.adapter.out.persistence;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

import com.paylink.notifications.domain.NotificationStatus;

/** Spring Data access to {@code notify.notifications}. */
interface NotificationJpaRepository extends JpaRepository<NotificationEntity, UUID> {

    List<NotificationEntity> findByStatusOrderByCreatedAt(NotificationStatus status, Limit limit);
}
