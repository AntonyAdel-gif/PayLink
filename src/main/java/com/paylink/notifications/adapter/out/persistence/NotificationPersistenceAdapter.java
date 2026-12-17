package com.paylink.notifications.adapter.out.persistence;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;

import com.paylink.notifications.domain.Notification;
import com.paylink.notifications.domain.NotificationStatus;
import com.paylink.notifications.domain.NotificationTemplate;
import com.paylink.notifications.port.out.NotificationRepository;
import com.paylink.notifications.port.out.NotificationTemplateRepository;
import com.paylink.notifications.port.out.ProcessedEventRepository;

/** The notify schema behind the Notifications ports (ADR-0003: only this module reads or writes it). */
@Component
class NotificationPersistenceAdapter
        implements NotificationRepository, NotificationTemplateRepository, ProcessedEventRepository {

    private final NotificationJpaRepository notifications;
    private final NotificationTemplateJpaRepository templates;
    private final ProcessedEventJpaRepository processedEvents;

    NotificationPersistenceAdapter(NotificationJpaRepository notifications,
            NotificationTemplateJpaRepository templates, ProcessedEventJpaRepository processedEvents) {
        this.notifications = notifications;
        this.templates = templates;
        this.processedEvents = processedEvents;
    }

    @Override
    public Notification save(Notification notification) {
        boolean isNew = !notifications.existsById(notification.getId());
        notifications.save(NotificationEntity.fromDomain(notification, isNew));
        return notification;
    }

    @Override
    public List<Notification> findPending(int limit) {
        return notifications.findByStatusOrderByCreatedAt(NotificationStatus.PENDING, Limit.of(limit)).stream()
                .map(NotificationEntity::toDomain).toList();
    }

    @Override
    public List<NotificationTemplate> findByCode(String code) {
        return templates.findByCodeOrderByChannel(code).stream().map(NotificationTemplateEntity::toDomain).toList();
    }

    /**
     * Two deliveries of one event at the same moment both pass the check, but the primary key lets only one
     * commit; the other rolls back and its redelivery is then seen as a duplicate.
     */
    @Override
    public boolean markProcessed(UUID eventId, Instant processedAt) {
        if (processedEvents.existsById(eventId)) {
            return false;
        }
        processedEvents.save(new ProcessedEventEntity(eventId, processedAt));
        return true;
    }
}
