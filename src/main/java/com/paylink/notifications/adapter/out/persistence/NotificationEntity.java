package com.paylink.notifications.adapter.out.persistence;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

import org.hibernate.annotations.Nationalized;
import org.springframework.data.domain.Persistable;

import com.paylink.notifications.domain.Notification;
import com.paylink.notifications.domain.NotificationChannel;
import com.paylink.notifications.domain.NotificationStatus;

/** Row of {@code notify.notifications}. */
@Entity
@Table(schema = "notify", name = "notifications")
class NotificationEntity implements Persistable<UUID> {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "payment_reference", length = 40)
    private String paymentReference;

    @Column(name = "template_id")
    private UUID templateId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private NotificationChannel channel;

    @Nationalized
    @Column(nullable = false, length = 100)
    private String recipient;

    @Nationalized
    @Column(nullable = false, length = 1000)
    private String body;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NotificationStatus status;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "last_attempt_at")
    private Instant lastAttemptAt;

    @Nationalized
    @Column(name = "last_error", length = 500)
    private String lastError;

    @Transient
    private boolean isNew;

    protected NotificationEntity() {
        // for JPA
    }

    static NotificationEntity fromDomain(Notification n, boolean isNew) {
        NotificationEntity entity = new NotificationEntity();
        entity.id = n.getId();
        entity.userId = n.getUserId();
        entity.paymentReference = n.getPaymentReference();
        entity.templateId = n.getTemplateId();
        entity.channel = n.getChannel();
        entity.recipient = n.getRecipient();
        entity.body = n.getBody();
        entity.createdAt = n.getCreatedAt();
        entity.status = n.getStatus();
        entity.attempts = n.getAttempts();
        entity.lastAttemptAt = n.getLastAttemptAt();
        entity.lastError = n.getLastError();
        entity.isNew = isNew;
        return entity;
    }

    Notification toDomain() {
        return new Notification(id, userId, paymentReference, templateId, channel, recipient, body, createdAt, status,
                attempts, lastAttemptAt, lastError);
    }

    @Override
    public UUID getId() {
        return id;
    }

    /** A notification built in memory is inserted without a select first; a loaded one is updated. */
    @Override
    public boolean isNew() {
        return isNew;
    }
}
