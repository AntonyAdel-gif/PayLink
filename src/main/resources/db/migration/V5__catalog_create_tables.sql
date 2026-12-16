-- V5: Biller Catalog tables (schema catalog only, ADR-0003) and the three billers of brief section 2.4.
-- Other modules (Payment, Fees) refer to these ids without cross-schema foreign keys.

CREATE TABLE catalog.billers (
    id        UNIQUEIDENTIFIER NOT NULL CONSTRAINT pk_billers PRIMARY KEY,
    code      VARCHAR(30)      NOT NULL CONSTRAINT uq_billers_code UNIQUE,
    name      NVARCHAR(100)    NOT NULL,
    category  VARCHAR(20)      NOT NULL
        CONSTRAINT ck_billers_category CHECK (category IN ('ELECTRICITY', 'WATER', 'MOBILE', 'INTERNET')),
    protocol  VARCHAR(50)      NOT NULL,
    active    BIT              NOT NULL
);

CREATE TABLE catalog.services (
    id          UNIQUEIDENTIFIER NOT NULL CONSTRAINT pk_services PRIMARY KEY,
    biller_id   UNIQUEIDENTIFIER NOT NULL CONSTRAINT fk_services_biller REFERENCES catalog.billers (id),
    name        NVARCHAR(100)    NOT NULL,
    min_amount  DECIMAL(19, 2)   NOT NULL,
    max_amount  DECIMAL(19, 2)   NOT NULL,
    active      BIT              NOT NULL,
    CONSTRAINT ck_services_limits CHECK (min_amount > 0 AND min_amount <= max_amount)
);

CREATE INDEX ix_services_biller_id ON catalog.services (biller_id);

CREATE TABLE catalog.required_fields (
    service_id   UNIQUEIDENTIFIER NOT NULL
        CONSTRAINT fk_required_fields_service REFERENCES catalog.services (id) ON DELETE CASCADE,
    field_order  INT              NOT NULL,
    name         VARCHAR(50)      NOT NULL,
    label        NVARCHAR(100)    NOT NULL,
    data_type    VARCHAR(20)      NOT NULL,
    is_required  BIT              NOT NULL,
    CONSTRAINT pk_required_fields PRIMARY KEY (service_id, field_order)
);
GO

-- Seed: ElectroCo, AquaCo and TopUpNet with fixed ids, so the mock billers, tests and demos can use them.
-- Limits are the single-payment limits of brief section 2.6 (5.00 to 10,000.00 EGP).
INSERT INTO catalog.billers (id, code, name, category, protocol, active) VALUES
    ('11111111-0000-0000-0000-000000000001', 'ELECTROCO', N'ElectroCo', 'ELECTRICITY', 'REST_JSON', 1),
    ('11111111-0000-0000-0000-000000000002', 'AQUACO', N'AquaCo', 'WATER', 'SOAP_XML', 1),
    ('11111111-0000-0000-0000-000000000003', 'TOPUPNET', N'TopUpNet', 'MOBILE', 'REST_JSON_ASYNC', 1);

INSERT INTO catalog.services (id, biller_id, name, min_amount, max_amount, active) VALUES
    ('22222222-0000-0000-0000-000000000001', '11111111-0000-0000-0000-000000000001', N'Electricity bill',
     5.00, 10000.00, 1),
    ('22222222-0000-0000-0000-000000000002', '11111111-0000-0000-0000-000000000002', N'Water bill',
     5.00, 10000.00, 1),
    ('22222222-0000-0000-0000-000000000003', '11111111-0000-0000-0000-000000000003', N'Mobile top-up',
     5.00, 10000.00, 1);

INSERT INTO catalog.required_fields (service_id, field_order, name, label, data_type, is_required) VALUES
    ('22222222-0000-0000-0000-000000000001', 0, 'meterNumber', N'Meter number', 'STRING', 1),
    ('22222222-0000-0000-0000-000000000002', 0, 'accountNumber', N'Account number', 'STRING', 1),
    ('22222222-0000-0000-0000-000000000003', 0, 'phoneNumber', N'Phone number', 'PHONE', 1);
GO
