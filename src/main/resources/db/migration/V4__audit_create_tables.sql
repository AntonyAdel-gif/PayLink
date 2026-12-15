-- V4: table of the Audit module (schema "audit" only, ADR-0003).
-- Every money movement and admin action has one record: who, when and why (FR-25, NFR-5).

CREATE TABLE audit.audit_logs (
    id          UNIQUEIDENTIFIER  NOT NULL CONSTRAINT pk_audit_logs PRIMARY KEY,
    actor_id    UNIQUEIDENTIFIER  NULL,        -- NULL only for automatic actions (actor_role = 'SYSTEM')
    actor_role  VARCHAR(20)       NOT NULL,
    action      VARCHAR(40)       NOT NULL,
    entity_type VARCHAR(40)       NOT NULL,
    entity_id   VARCHAR(100)      NOT NULL,
    amount      DECIMAL(19, 2)    NULL,        -- NULL for actions that move no money
    currency    VARCHAR(3)        NULL,
    reason      NVARCHAR(500)     NOT NULL,
    occurred_at DATETIMEOFFSET(6) NOT NULL,
    CONSTRAINT ck_audit_logs_actor CHECK (actor_id IS NOT NULL OR actor_role = 'SYSTEM'),
    CONSTRAINT ck_audit_logs_currency CHECK ((amount IS NULL AND currency IS NULL)
        OR (amount IS NOT NULL AND currency IS NOT NULL))
);
GO
CREATE INDEX ix_audit_logs_entity ON audit.audit_logs (entity_type, entity_id, occurred_at DESC);
CREATE INDEX ix_audit_logs_actor ON audit.audit_logs (actor_id, occurred_at DESC);
CREATE INDEX ix_audit_logs_occurred_at ON audit.audit_logs (occurred_at DESC);
GO

-- The audit log is append-only: the regulator must be able to trust it (US-26).
CREATE TRIGGER audit.trg_audit_logs_append_only ON audit.audit_logs
INSTEAD OF UPDATE, DELETE
AS
BEGIN
    THROW 50002, 'audit.audit_logs is append-only', 1;
END;
GO
