package com.paylink.notifications.adapter.out.persistence;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data access to {@code notify.notification_templates}. */
interface NotificationTemplateJpaRepository extends JpaRepository<NotificationTemplateEntity, UUID> {

    List<NotificationTemplateEntity> findByCodeOrderByChannel(String code);
}
