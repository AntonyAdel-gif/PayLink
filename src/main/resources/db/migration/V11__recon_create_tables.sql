-- V11: Reconciliation tables (schema recon only, ADR-0003; processed_events from ADR-0002).
-- payment_outcomes: Reconciliation's own copy of payment outcomes, fed by payment events (it never reads the
--   payment schema). payment_date is the local day (Africa/Cairo) the payment reached its first outcome.
-- settlement_files / settlement_records: each file a run read, line by line, so support can see what the biller
--   sent. A biller is named by its code, not a foreign key: no foreign keys across schemas (ADR-0003).
-- reconciliation_reports / reconciliation_differences: FR-26, the result of each run (hard case 7).

CREATE TABLE recon.payment_outcomes (
    payment_reference  VARCHAR(40)       NOT NULL CONSTRAINT pk_payment_outcomes PRIMARY KEY,
    biller_code        VARCHAR(30)       NOT NULL,
    amount             DECIMAL(19, 2)    NOT NULL,
    currency           VARCHAR(3)         NOT NULL,
    status             VARCHAR(20)       NOT NULL
        CONSTRAINT ck_payment_outcomes_status CHECK (status IN ('UNKNOWN', 'FAILED', 'REFUNDED', 'COMPLETED')),
    payment_date       DATE              NOT NULL,
    updated_at         DATETIMEOFFSET(6) NOT NULL
);
GO

-- a run reads one biller's payments of one day
CREATE INDEX ix_payment_outcomes_biller_date ON recon.payment_outcomes (biller_code, payment_date);
GO

CREATE TABLE recon.processed_events (
    event_id      UNIQUEIDENTIFIER  NOT NULL CONSTRAINT pk_recon_processed_events PRIMARY KEY,
    processed_at  DATETIMEOFFSET(6) NOT NULL
);
GO

CREATE TABLE recon.settlement_files (
    id            UNIQUEIDENTIFIER  NOT NULL CONSTRAINT pk_settlement_files PRIMARY KEY,
    biller_code   VARCHAR(30)       NOT NULL,
    file_date     DATE              NOT NULL,
    file_name     NVARCHAR(200)     NULL,
    record_count  INT               NOT NULL,
    received_at   DATETIMEOFFSET(6) NOT NULL
);
GO

CREATE TABLE recon.settlement_records (
    id                  UNIQUEIDENTIFIER NOT NULL CONSTRAINT pk_settlement_records PRIMARY KEY,
    settlement_file_id  UNIQUEIDENTIFIER NOT NULL
        CONSTRAINT fk_settlement_records_file REFERENCES recon.settlement_files (id),
    line_number         INT              NOT NULL,
    payment_reference   VARCHAR(40)      NOT NULL,
    biller_reference    VARCHAR(60)      NULL,
    account             VARCHAR(40)      NULL,
    amount              DECIMAL(19, 2)   NOT NULL
);
GO

CREATE INDEX ix_settlement_records_file ON recon.settlement_records (settlement_file_id);
GO

CREATE TABLE recon.reconciliation_reports (
    id                  UNIQUEIDENTIFIER  NOT NULL CONSTRAINT pk_reconciliation_reports PRIMARY KEY,
    settlement_file_id  UNIQUEIDENTIFIER  NOT NULL
        CONSTRAINT fk_reconciliation_reports_file REFERENCES recon.settlement_files (id),
    biller_code         VARCHAR(30)       NOT NULL,
    settlement_date     DATE              NOT NULL,
    run_at              DATETIMEOFFSET(6) NOT NULL,
    total_matched       INT               NOT NULL,
    total_differences   INT               NOT NULL
);
GO

CREATE INDEX ix_reconciliation_reports_date ON recon.reconciliation_reports (settlement_date);
GO

CREATE TABLE recon.reconciliation_differences (
    id                 UNIQUEIDENTIFIER NOT NULL CONSTRAINT pk_reconciliation_differences PRIMARY KEY,
    report_id          UNIQUEIDENTIFIER NOT NULL
        CONSTRAINT fk_reconciliation_differences_report REFERENCES recon.reconciliation_reports (id),
    position_no        INT              NOT NULL,
    payment_reference  VARCHAR(40)      NOT NULL,
    difference_type    VARCHAR(30)      NOT NULL
        CONSTRAINT ck_reconciliation_differences_type CHECK (difference_type IN ('MISSING_IN_PAYLINK',
            'MISSING_IN_FILE', 'STATUS_MISMATCH', 'AMOUNT_MISMATCH', 'DUPLICATE_IN_FILE')),
    description        NVARCHAR(500)    NOT NULL,
    reviewed           BIT              NOT NULL CONSTRAINT df_reconciliation_differences_reviewed DEFAULT 0
);
GO

CREATE INDEX ix_reconciliation_differences_report ON recon.reconciliation_differences (report_id);
GO
