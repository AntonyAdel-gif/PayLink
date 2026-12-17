package com.paylink.notifications.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.paylink.common.domain.DomainException;

/**
 * One SMS or push message about a payment, with its delivery attempts (FR-22, FR-23).
 *
 * <p>Retry rule (hard case 5): every failed send adds an attempt; when the attempts reach the maximum (3) the
 * message becomes UNDELIVERED and is never tried again. A failure here never touches the payment, which was
 * committed before the event was published (ADR-0002).
 */
public class Notification {

    public static final String NOT_PENDING = "NOTIFICATION_NOT_PENDING";
    static final int MAX_ERROR_LENGTH = 500;

    private final UUID id;
    private final UUID userId;
    private final String paymentReference;
    private final UUID templateId;
    private final NotificationChannel channel;
    private final String recipient;
    private final String body;
    private final Instant createdAt;
    private NotificationStatus status;
    private int attempts;
    private Instant lastAttemptAt;
    private String lastError;

    public Notification(UUID id, UUID userId, String paymentReference, UUID templateId, NotificationChannel channel,
            String recipient, String body, Instant createdAt, NotificationStatus status, int attempts,
            Instant lastAttemptAt, String lastError) {
        this.id = Objects.requireNonNull(id, "id");
        this.userId = Objects.requireNonNull(userId, "userId");
        this.paymentReference = paymentReference;
        this.templateId = templateId;
        this.channel = Objects.requireNonNull(channel, "channel");
        this.recipient = Objects.requireNonNull(recipient, "recipient");
        this.body = Objects.requireNonNull(body, "body");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.status = Objects.requireNonNull(status, "status");
        this.attempts = attempts;
        this.lastAttemptAt = lastAttemptAt;
        this.lastError = lastError;
    }

    /** A new message, not tried yet. */
    public static Notification create(UUID userId, String paymentReference, NotificationTemplate template,
            String recipient, String body, Instant now) {
        return new Notification(UUID.randomUUID(), userId, paymentReference, template.id(), template.channel(),
                recipient, body, now, NotificationStatus.PENDING, 0, null, null);
    }

    public void recordSent(Instant now) {
        requirePending();
        attempts++;
        lastAttemptAt = now;
        lastError = null;
        status = NotificationStatus.SENT;
    }

    /** Counts a failed attempt; the message becomes UNDELIVERED when {@code maxAttempts} is reached. */
    public void recordFailure(String error, Instant now, int maxAttempts) {
        requirePending();
        attempts++;
        lastAttemptAt = now;
        String text = error == null || error.isBlank() ? "unknown error" : error;
        lastError = text.substring(0, Math.min(text.length(), MAX_ERROR_LENGTH));
        if (attempts >= maxAttempts) {
            status = NotificationStatus.UNDELIVERED;
        }
    }

    public boolean isPending() {
        return status == NotificationStatus.PENDING;
    }

    private void requirePending() {
        if (!isPending()) {
            throw new DomainException(NOT_PENDING, "notification " + id + " is already " + status);
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getPaymentReference() {
        return paymentReference;
    }

    public UUID getTemplateId() {
        return templateId;
    }

    public NotificationChannel getChannel() {
        return channel;
    }

    public String getRecipient() {
        return recipient;
    }

    public String getBody() {
        return body;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public NotificationStatus getStatus() {
        return status;
    }

    public int getAttempts() {
        return attempts;
    }

    public Instant getLastAttemptAt() {
        return lastAttemptAt;
    }

    public String getLastError() {
        return lastError;
    }
}
