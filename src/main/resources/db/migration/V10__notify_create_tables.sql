-- V10: Notifications tables (schema notify only, ADR-0003; processed_events from ADR-0002).
-- notification_templates: the text of each message, per payment outcome (code) and channel. An outcome with no
-- row sends no message (PAYMENT_REJECTED: the customer already sees the rejection in the API answer).
-- notifications: every SMS and push message with its delivery attempts (FR-23: 3 attempts, then UNDELIVERED).
-- processed_events: payment events already handled, so a repeated delivery from RabbitMQ sends nothing twice.

CREATE TABLE notify.notification_templates (
    id       UNIQUEIDENTIFIER NOT NULL CONSTRAINT pk_notification_templates PRIMARY KEY,
    code     VARCHAR(50)      NOT NULL,
    channel  VARCHAR(10)      NOT NULL CONSTRAINT ck_notification_templates_channel CHECK (channel IN ('SMS', 'PUSH')),
    text     NVARCHAR(500)    NOT NULL,
    CONSTRAINT uq_notification_templates_code_channel UNIQUE (code, channel)
);
GO

INSERT INTO notify.notification_templates (id, code, channel, text) VALUES
    ('55555555-0000-0000-0000-000000000001', 'PAYMENT_COMPLETED', 'SMS',
     N'PayLink: your payment {reference} of {amount} to {biller} is complete. Fee: {fee}.'),
    ('55555555-0000-0000-0000-000000000002', 'PAYMENT_COMPLETED', 'PUSH',
     N'Payment {reference} of {amount} to {biller} completed.'),
    ('55555555-0000-0000-0000-000000000003', 'PAYMENT_FAILED', 'SMS',
     N'PayLink: your payment {reference} of {amount} to {biller} failed: {reason}. The held money is returned to your wallet.'),
    ('55555555-0000-0000-0000-000000000004', 'PAYMENT_UNKNOWN', 'SMS',
     N'PayLink: your payment {reference} of {amount} to {biller} is being processed. We will send you the result.'),
    ('55555555-0000-0000-0000-000000000005', 'PAYMENT_REFUNDED', 'SMS',
     N'PayLink: {refunded} for payment {reference} was returned to your wallet.');
GO

-- user_id refers to wallet.users and payment_reference to payment.payments by value only: no foreign keys
-- across schemas (ADR-0003). The reference is stored because the payment events carry it, not the payment id.
CREATE TABLE notify.notifications (
    id                 UNIQUEIDENTIFIER  NOT NULL CONSTRAINT pk_notifications PRIMARY KEY,
    user_id            UNIQUEIDENTIFIER  NOT NULL,
    payment_reference  VARCHAR(40)       NULL,
    template_id        UNIQUEIDENTIFIER  NULL
        CONSTRAINT fk_notifications_template REFERENCES notify.notification_templates (id),
    channel            VARCHAR(10)       NOT NULL
        CONSTRAINT ck_notifications_channel CHECK (channel IN ('SMS', 'PUSH')),
    recipient          NVARCHAR(100)     NOT NULL,
    body               NVARCHAR(1000)    NOT NULL,
    status             VARCHAR(20)       NOT NULL
        CONSTRAINT ck_notifications_status CHECK (status IN ('PENDING', 'SENT', 'UNDELIVERED')),
    attempts           INT               NOT NULL CONSTRAINT ck_notifications_attempts CHECK (attempts >= 0),
    created_at         DATETIMEOFFSET(6) NOT NULL,
    last_attempt_at    DATETIMEOFFSET(6) NULL,
    last_error         NVARCHAR(500)     NULL
);
GO

-- the retry job reads pending messages, oldest first
CREATE INDEX ix_notifications_pending ON notify.notifications (created_at) WHERE status = 'PENDING';
GO
CREATE INDEX ix_notifications_payment ON notify.notifications (payment_reference);
GO

CREATE TABLE notify.processed_events (
    event_id      UNIQUEIDENTIFIER  NOT NULL CONSTRAINT pk_processed_events PRIMARY KEY,
    processed_at  DATETIMEOFFSET(6) NOT NULL
);
GO
