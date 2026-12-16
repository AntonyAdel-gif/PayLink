-- V6: Fees and Commissions tables (schema fees only, ADR-0003).
-- No seed rows: a service without a row in fees.fee_rules uses the default of its category
-- (paylink.fees in application.yml). An admin's rule (FR-24) is stored here and wins over the default.
-- biller_id and service_id refer to the catalog schema by id only, with no cross-schema foreign key.

CREATE TABLE fees.fee_rules (
    service_id      UNIQUEIDENTIFIER NOT NULL CONSTRAINT pk_fee_rules PRIMARY KEY,
    fee_type        VARCHAR(20)      NOT NULL
        CONSTRAINT ck_fee_rules_type CHECK (fee_type IN ('FIXED', 'PERCENTAGE', 'TIERED')),
    fixed_amount    DECIMAL(19, 2)   NULL,
    percent_rate    DECIMAL(9, 4)    NULL,
    minimum_fee     DECIMAL(19, 2)   NULL,
    tier_threshold  DECIMAL(19, 2)   NULL,
    low_fee         DECIMAL(19, 2)   NULL,
    high_fee        DECIMAL(19, 2)   NULL
);

CREATE TABLE fees.promotions (
    id          UNIQUEIDENTIFIER NOT NULL CONSTRAINT pk_promotions PRIMARY KEY,
    biller_id   UNIQUEIDENTIFIER NOT NULL,
    start_date  DATE             NOT NULL,
    end_date    DATE             NOT NULL,
    CONSTRAINT ck_promotions_dates CHECK (end_date >= start_date)
);

CREATE INDEX ix_promotions_biller_id ON fees.promotions (biller_id);
