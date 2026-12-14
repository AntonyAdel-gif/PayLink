-- V2: one SQL Server schema per module (ADR-0003).
-- Only the owning module's persistence adapter may read or write a schema's tables.
-- Later migrations each touch ONE schema and name it, e.g. V3__wallet_create_tables.sql.
-- CREATE SCHEMA must be the only statement in its batch, hence EXEC and GO.

IF SCHEMA_ID(N'wallet') IS NULL EXEC (N'CREATE SCHEMA wallet');          -- Accounts and Wallet
GO
IF SCHEMA_ID(N'catalog') IS NULL EXEC (N'CREATE SCHEMA catalog');        -- Biller Catalog
GO
IF SCHEMA_ID(N'fees') IS NULL EXEC (N'CREATE SCHEMA fees');              -- Fees and Commissions
GO
IF SCHEMA_ID(N'fraud') IS NULL EXEC (N'CREATE SCHEMA fraud');            -- Fraud Checks
GO
IF SCHEMA_ID(N'payment') IS NULL EXEC (N'CREATE SCHEMA payment');        -- Payment Processing
GO
IF SCHEMA_ID(N'notify') IS NULL EXEC (N'CREATE SCHEMA notify');          -- Notifications
GO
IF SCHEMA_ID(N'recon') IS NULL EXEC (N'CREATE SCHEMA recon');            -- Reconciliation
GO
IF SCHEMA_ID(N'audit') IS NULL EXEC (N'CREATE SCHEMA audit');            -- Audit
GO
IF SCHEMA_ID(N'config') IS NULL EXEC (N'CREATE SCHEMA config');          -- shared settings (system_settings)
GO
