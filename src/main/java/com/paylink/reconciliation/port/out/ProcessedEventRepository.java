package com.paylink.reconciliation.port.out;

import java.time.Instant;
import java.util.UUID;

/** Payment events this module already handled, so a repeated delivery changes nothing (ADR-0002). */
public interface ProcessedEventRepository {

    /** @return false if the event was already processed */
    boolean markProcessed(UUID eventId, Instant processedAt);
}
