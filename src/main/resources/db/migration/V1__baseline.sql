-- V1: baseline migration.
-- Phase 1 has no business tables yet. Flyway applies this file and creates its
-- flyway_schema_history table, which proves the migration pipeline works.
-- Phase 2 adds V2__..., V3__... with the PayLink tables (wallets, ledger, payments, ...).
SELECT 1;
