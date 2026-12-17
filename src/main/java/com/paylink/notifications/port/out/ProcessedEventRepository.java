package com.paylink.notifications.port.out;

import java.time.Instant;
import java.util.UUID;

/**
 * Event ids this module has already handled (notify.processed_events, ADR-0002). RabbitMQ delivers at least once,
 * so the same event can arrive twice.
 */
public interface ProcessedEventRepository {

    /** Records the event; false if it was already recorded (a duplicate delivery). */
    boolean markProcessed(UUID eventId, Instant processedAt);
}
