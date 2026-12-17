package com.paylink.notifications.adapter.out.persistence;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Nationalized;

import com.paylink.notifications.domain.NotificationChannel;
import com.paylink.notifications.domain.NotificationTemplate;

/** Row of {@code notify.notification_templates} (seeded by V10). */
@Entity
@Table(schema = "notify", name = "notification_templates")
class NotificationTemplateEntity {

    @Id
    private UUID id;

    @Column(nullable = false, length = 50)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private NotificationChannel channel;

    @Nationalized
    @Column(nullable = false, length = 500)
    private String text;

    protected NotificationTemplateEntity() {
        // for JPA
    }

    NotificationTemplate toDomain() {
        return new NotificationTemplate(id, code, channel, text);
    }
}
