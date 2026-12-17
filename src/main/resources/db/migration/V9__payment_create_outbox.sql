-- V9: transactional outbox of the Payment Processing module (schema "payment" only, ADR-0002 section 3.2).
-- An event row is written in the same transaction as the payment change, so it exists if and only if that change
-- committed. OutboxRelay sends unsent rows to RabbitMQ and then sets sent_at.

CREATE TABLE payment.outbox_events (
    id           UNIQUEIDENTIFIER  NOT NULL CONSTRAINT pk_outbox_events PRIMARY KEY,   -- the event's eventId
    event_type   VARCHAR(50)       NOT NULL,
    routing_key  VARCHAR(100)      NOT NULL,
    payload      NVARCHAR(MAX)     NOT NULL,                                            -- IntegrationEventJson
    created_at   DATETIMEOFFSET(6) NOT NULL,
    sent_at      DATETIMEOFFSET(6) NULL,
    attempts     INT               NOT NULL CONSTRAINT df_outbox_events_attempts DEFAULT 0,
    last_error   NVARCHAR(500)     NULL
);
GO

-- the relay reads unsent rows, oldest first
CREATE INDEX ix_outbox_events_unsent ON payment.outbox_events (created_at) WHERE sent_at IS NULL;
GO
