-- V7: tables of the Payment Processing module (schema "payment" only, ADR-0003).
-- References to other modules (payer, wallet, service, hold) are plain columns with no cross-schema foreign key.

CREATE TABLE payment.payments (
    id                UNIQUEIDENTIFIER  NOT NULL CONSTRAINT pk_payments PRIMARY KEY,
    reference         VARCHAR(40)       NOT NULL CONSTRAINT uq_payments_reference UNIQUE,
    idempotency_key   VARCHAR(100)      NOT NULL,
    payer_user_id     UNIQUEIDENTIFIER  NOT NULL,
    wallet_id         UNIQUEIDENTIFIER  NOT NULL,
    agent_payment     BIT               NOT NULL,
    service_id        UNIQUEIDENTIFIER  NOT NULL,
    biller_code       VARCHAR(40)       NOT NULL,
    account_ref       NVARCHAR(100)     NOT NULL,
    amount            DECIMAL(19, 2)    NOT NULL CONSTRAINT ck_payments_amount CHECK (amount > 0),
    fee               DECIMAL(19, 2)    NOT NULL CONSTRAINT ck_payments_fee CHECK (fee >= 0),
    total             DECIMAL(19, 2)    NOT NULL,
    status            VARCHAR(20)       NOT NULL
        CONSTRAINT ck_payments_status CHECK (status IN ('INITIATED', 'FUNDS_HELD', 'SENT_TO_BILLER', 'COMPLETED',
                                                        'FAILED', 'UNKNOWN', 'REJECTED', 'REFUNDED')),
    status_reason     NVARCHAR(500)     NULL,
    hold_id           UNIQUEIDENTIFIER  NULL,
    biller_reference  VARCHAR(100)      NULL,
    requery_attempts  INT               NOT NULL CONSTRAINT df_payments_requery_attempts DEFAULT 0,
    unknown_since     DATETIMEOFFSET(6) NULL,
    next_requery_at   DATETIMEOFFSET(6) NULL,
    created_at        DATETIMEOFFSET(6) NOT NULL,
    updated_at        DATETIMEOFFSET(6) NOT NULL,
    CONSTRAINT ck_payments_total CHECK (total = amount + fee),
    -- FR-10, hard case 1: one payment per payer and idempotency key, even for two requests at the same moment
    CONSTRAINT uq_payments_payer_key UNIQUE (payer_user_id, idempotency_key)
);
GO

-- daily limit and velocity rule: the payer's payments since a moment
CREATE INDEX ix_payments_payer_created ON payment.payments (payer_user_id, created_at);
GO

-- re-query job: Unknown payments that are due
CREATE INDEX ix_payments_requery ON payment.payments (status, next_requery_at) WHERE next_requery_at IS NOT NULL;
GO

-- the customer's inputs for the biller, e.g. meterNumber (FR-7)
CREATE TABLE payment.payment_fields (
    payment_id  UNIQUEIDENTIFIER NOT NULL CONSTRAINT fk_payment_fields_payment REFERENCES payment.payments (id),
    field_name  NVARCHAR(50)     NOT NULL,
    field_value NVARCHAR(200)    NOT NULL,
    CONSTRAINT pk_payment_fields PRIMARY KEY (payment_id, field_name)
);
GO

-- every state change with its time (FR-20); rows are only ever inserted
CREATE TABLE payment.payment_status_history (
    id          UNIQUEIDENTIFIER  NOT NULL CONSTRAINT pk_payment_status_history PRIMARY KEY,
    payment_id  UNIQUEIDENTIFIER  NOT NULL
        CONSTRAINT fk_payment_status_history_payment REFERENCES payment.payments (id),
    seq         INT               NOT NULL,
    from_status VARCHAR(20)       NULL,
    to_status   VARCHAR(20)       NOT NULL,
    reason      NVARCHAR(500)     NULL,
    occurred_at DATETIMEOFFSET(6) NOT NULL,
    CONSTRAINT uq_payment_status_history_seq UNIQUE (payment_id, seq)
);
GO

CREATE TRIGGER payment.trg_payment_status_history_append_only
ON payment.payment_status_history
INSTEAD OF UPDATE, DELETE
AS
BEGIN
    THROW 50003, 'payment.payment_status_history is append-only', 1;
END;
GO

-- processed biller callbacks, so a duplicate callback is ignored (FR-14, hard case 6)
CREATE TABLE payment.biller_callbacks (
    biller_code       VARCHAR(40)       NOT NULL,
    callback_id       VARCHAR(100)      NOT NULL,
    payment_reference VARCHAR(40)       NOT NULL,
    received_at       DATETIMEOFFSET(6) NOT NULL,
    CONSTRAINT pk_biller_callbacks PRIMARY KEY (biller_code, callback_id)
);
GO
