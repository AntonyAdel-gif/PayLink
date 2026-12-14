package com.paylink.common.events;

import java.time.Instant;
import java.util.UUID;

/**
 * An event that crosses a module boundary (ADR-0002).
 *
 * <p>{@code eventId} is unique per event: consumers store it to ignore duplicate deliveries
 * (at-least-once delivery + idempotent consumer). {@code schemaVersion} grows only on a breaking change.
 */
public interface IntegrationEvent {

    /** Current version of every event contract in this package. */
    int SCHEMA_VERSION = 1;

    UUID eventId();

    Instant occurredAt();

    int schemaVersion();
}
