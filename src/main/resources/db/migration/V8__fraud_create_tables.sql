-- V8: Fraud Checks table (schema fraud only, ADR-0003).
-- fraud.limits holds at most one row: the limits an admin set (FR-24). Until an admin changes them there is
-- no row, and the defaults of brief section 2.6 come from paylink.limits and paylink.velocity in
-- application.yml. Durations are stored in seconds.

CREATE TABLE fraud.limits (
    id                       INT            NOT NULL CONSTRAINT pk_limits PRIMARY KEY
        CONSTRAINT ck_limits_one_row CHECK (id = 1),
    basic_daily_limit        DECIMAL(19, 2) NOT NULL,
    verified_daily_limit     DECIMAL(19, 2) NOT NULL,
    min_single_payment       DECIMAL(19, 2) NOT NULL,
    max_single_payment       DECIMAL(19, 2) NOT NULL,
    velocity_max_payments    INT            NOT NULL,
    velocity_window_seconds  BIGINT         NOT NULL,
    velocity_block_seconds   BIGINT         NOT NULL,
    CONSTRAINT ck_limits_values CHECK (basic_daily_limit > 0 AND verified_daily_limit > 0
        AND min_single_payment > 0 AND min_single_payment <= max_single_payment
        AND velocity_max_payments >= 1 AND velocity_window_seconds > 0 AND velocity_block_seconds > 0)
);
