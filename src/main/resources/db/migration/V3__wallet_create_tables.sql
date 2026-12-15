-- V3: tables of the Accounts and Wallet module (schema "wallet" only, ADR-0003).
-- Balances are NOT stored: available = SUM(ledger_entries.amount), held = SUM(ACTIVE holds) (FR-3, FR-5).
-- References to other modules (payment_reference) are plain columns with no cross-schema foreign key.

CREATE TABLE wallet.users (
    id                 UNIQUEIDENTIFIER  NOT NULL CONSTRAINT pk_users PRIMARY KEY,
    name               NVARCHAR(100)     NOT NULL,
    phone_number       VARCHAR(20)       NOT NULL CONSTRAINT uq_users_phone_number UNIQUE,
    role               VARCHAR(20)       NOT NULL
        CONSTRAINT ck_users_role CHECK (role IN ('CUSTOMER', 'AGENT', 'ADMIN', 'SUPPORT')),
    verification_level VARCHAR(20)       NULL
        CONSTRAINT ck_users_verification_level CHECK (verification_level IN ('BASIC', 'VERIFIED')),
    blocked            BIT               NOT NULL CONSTRAINT df_users_blocked DEFAULT 0,
    blocked_until      DATETIMEOFFSET(6) NULL,
    created_at         DATETIMEOFFSET(6) NOT NULL,
    -- only customers have a verification level, and every customer has one (FR-1, FR-2)
    CONSTRAINT ck_users_level_for_customers CHECK (
        (role = 'CUSTOMER' AND verification_level IS NOT NULL)
        OR (role <> 'CUSTOMER' AND verification_level IS NULL))
);
GO

CREATE TABLE wallet.wallets (
    id            UNIQUEIDENTIFIER NOT NULL CONSTRAINT pk_wallets PRIMARY KEY,
    owner_user_id UNIQUEIDENTIFIER NULL CONSTRAINT fk_wallets_owner REFERENCES wallet.users (id),
    owner_type    VARCHAR(20)      NOT NULL
        CONSTRAINT ck_wallets_owner_type CHECK (owner_type IN ('CUSTOMER', 'AGENT', 'SYSTEM')),
    currency      VARCHAR(3)       NOT NULL CONSTRAINT df_wallets_currency DEFAULT 'EGP',
    -- the SYSTEM fee-income wallet has no owner; every other wallet has one
    CONSTRAINT ck_wallets_owner CHECK (
        (owner_type = 'SYSTEM' AND owner_user_id IS NULL)
        OR (owner_type <> 'SYSTEM' AND owner_user_id IS NOT NULL))
);
GO
CREATE UNIQUE INDEX ux_wallets_owner_user_id ON wallet.wallets (owner_user_id) WHERE owner_user_id IS NOT NULL;
CREATE UNIQUE INDEX ux_wallets_single_system ON wallet.wallets (owner_type) WHERE owner_type = 'SYSTEM';
GO

CREATE TABLE wallet.holds (
    id                UNIQUEIDENTIFIER  NOT NULL CONSTRAINT pk_holds PRIMARY KEY,
    wallet_id         UNIQUEIDENTIFIER  NOT NULL CONSTRAINT fk_holds_wallet REFERENCES wallet.wallets (id),
    payment_reference VARCHAR(40)       NOT NULL CONSTRAINT uq_holds_payment_reference UNIQUE,
    amount            DECIMAL(19, 2)    NOT NULL CONSTRAINT ck_holds_amount CHECK (amount > 0),
    status            VARCHAR(20)       NOT NULL
        CONSTRAINT ck_holds_status CHECK (status IN ('ACTIVE', 'CAPTURED', 'RELEASED')),
    created_at        DATETIMEOFFSET(6) NOT NULL,
    closed_at         DATETIMEOFFSET(6) NULL
);
GO
CREATE INDEX ix_holds_wallet_status ON wallet.holds (wallet_id, status);
GO

CREATE TABLE wallet.ledger_entries (
    id                UNIQUEIDENTIFIER  NOT NULL CONSTRAINT pk_ledger_entries PRIMARY KEY,
    wallet_id         UNIQUEIDENTIFIER  NOT NULL CONSTRAINT fk_ledger_entries_wallet REFERENCES wallet.wallets (id),
    type              VARCHAR(20)       NOT NULL
        CONSTRAINT ck_ledger_entries_type CHECK (type IN
            ('TOPUP', 'HOLD', 'HOLD_RELEASE', 'FEE_INCOME', 'COMMISSION', 'COMMISSION_PAID', 'REFUND')),
    amount            DECIMAL(19, 2)    NOT NULL CONSTRAINT ck_ledger_entries_amount CHECK (amount <> 0),
    hold_id           UNIQUEIDENTIFIER  NULL CONSTRAINT fk_ledger_entries_hold REFERENCES wallet.holds (id),
    payment_reference VARCHAR(40)       NULL,
    source            VARCHAR(20)       NULL,
    reason            NVARCHAR(500)     NOT NULL,
    created_by        UNIQUEIDENTIFIER  NULL,   -- NULL only for automatic entries
    created_at        DATETIMEOFFSET(6) NOT NULL
);
GO
CREATE INDEX ix_ledger_entries_wallet_created ON wallet.ledger_entries (wallet_id, created_at DESC) INCLUDE (amount);
CREATE INDEX ix_ledger_entries_payment_reference ON wallet.ledger_entries (payment_reference, type);
GO

-- FR-5: the ledger is append-only. Any UPDATE or DELETE is refused by the database itself.
CREATE TRIGGER wallet.trg_ledger_entries_append_only ON wallet.ledger_entries
INSTEAD OF UPDATE, DELETE
AS
BEGIN
    THROW 50001, 'wallet.ledger_entries is append-only: add a compensating entry instead', 1;
END;
GO

CREATE TABLE wallet.refund_requests (
    id                UNIQUEIDENTIFIER  NOT NULL CONSTRAINT pk_refund_requests PRIMARY KEY,
    customer_id       UNIQUEIDENTIFIER  NOT NULL CONSTRAINT fk_refund_requests_customer REFERENCES wallet.users (id),
    wallet_id         UNIQUEIDENTIFIER  NOT NULL CONSTRAINT fk_refund_requests_wallet REFERENCES wallet.wallets (id),
    payment_reference VARCHAR(40)       NOT NULL CONSTRAINT uq_refund_requests_payment_reference UNIQUE,
    amount            DECIMAL(19, 2)    NOT NULL CONSTRAINT ck_refund_requests_amount CHECK (amount > 0),
    reason            NVARCHAR(500)     NULL,
    status            VARCHAR(20)       NOT NULL
        CONSTRAINT ck_refund_requests_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    requested_at      DATETIMEOFFSET(6) NOT NULL,
    decided_at        DATETIMEOFFSET(6) NULL,
    decided_by        UNIQUEIDENTIFIER  NULL,
    decision_reason   NVARCHAR(500)     NULL
);
GO

-- PayLink's own fee-income wallet: receives service fees and pays agent commissions (FR-17).
INSERT INTO wallet.wallets (id, owner_user_id, owner_type, currency)
VALUES ('00000000-0000-0000-0000-000000000001', NULL, 'SYSTEM', 'EGP');

-- Demo staff, so a fresh stack can be tried from Swagger UI (there is no endpoint that creates them).
-- Pass these ids in the X-User-Id header.
INSERT INTO wallet.users (id, name, phone_number, role, verification_level, blocked, blocked_until, created_at)
VALUES
    ('00000000-0000-0000-0000-00000000a001', N'Demo Admin',   '01000000001', 'ADMIN',   NULL, 0, NULL, SYSDATETIMEOFFSET()),
    ('00000000-0000-0000-0000-00000000a002', N'Demo Support', '01000000002', 'SUPPORT', NULL, 0, NULL, SYSDATETIMEOFFSET()),
    ('00000000-0000-0000-0000-00000000a003', N'Demo Agent',   '01000000003', 'AGENT',   NULL, 0, NULL, SYSDATETIMEOFFSET());
INSERT INTO wallet.wallets (id, owner_user_id, owner_type, currency)
VALUES ('00000000-0000-0000-0000-00000000b003', '00000000-0000-0000-0000-00000000a003', 'AGENT', 'EGP');
GO
