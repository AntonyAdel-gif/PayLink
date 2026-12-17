package com.paylink.payment.adapter.out.events;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

import org.hibernate.annotations.Nationalized;
import org.springframework.data.domain.Persistable;

/** Row of {@code payment.outbox_events}: one integration event waiting to be, or already, sent to RabbitMQ. */
@Entity
@Table(schema = "payment", name = "outbox_events")
class OutboxEventEntity implements Persistable<UUID> {

    static final int MAX_ERROR_LENGTH = 500;

    @Id
    private UUID id;

    @Column(name = "event_type", nullable = false, length = 50)
    private String eventType;

    @Column(name = "routing_key", nullable = false, length = 100)
    private String routingKey;

    @Nationalized
    @Column(nullable = false, columnDefinition = "nvarchar(max)")
    private String payload;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(nullable = false)
    private int attempts;

    @Nationalized
    @Column(name = "last_error", length = MAX_ERROR_LENGTH)
    private String lastError;

    @Transient
    private boolean isNew;

    protected OutboxEventEntity() {
        // for JPA
    }

    OutboxEventEntity(UUID id, String eventType, String routingKey, String payload, Instant createdAt) {
        this.id = id;
        this.eventType = eventType;
        this.routingKey = routingKey;
        this.payload = payload;
        this.createdAt = createdAt;
        this.isNew = true;
    }

    void markSent(Instant now) {
        sentAt = now;
        attempts++;
        lastError = null;
    }

    void markFailed(String error) {
        attempts++;
        lastError = error == null ? "unknown error"
                : error.substring(0, Math.min(error.length(), MAX_ERROR_LENGTH));
    }

    @Override
    public UUID getId() {
        return id;
    }

    /** New rows are inserted without a select first; loaded rows are updated. */
    @Override
    public boolean isNew() {
        return isNew;
    }

    String getEventType() {
        return eventType;
    }

    String getRoutingKey() {
        return routingKey;
    }

    String getPayload() {
        return payload;
    }

    Instant getSentAt() {
        return sentAt;
    }

    int getAttempts() {
        return attempts;
    }

    String getLastError() {
        return lastError;
    }
}
